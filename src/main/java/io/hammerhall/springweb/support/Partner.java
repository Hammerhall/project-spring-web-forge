package io.hammerhall.springweb.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;

/**
 * Чужие сервисы вместо сети. Встаёт на место построителя HTTP-клиентов Boot, поэтому его видят и {@code RestClient.Builder},
 * и группы {@code @HttpExchange}, а сроки ответа приходят сюда ровно такими, какими их собрал Boot из настроек.
 *
 * <pre>{@code
 * Partner partners = new Partner()
 *         .on("rates.example", call -> Answer.json(200, "{\"usd\": \"81.40\"}"))
 *         .on("slow.example", call -> Answer.json(200, "{}").after(Duration.ofSeconds(4)));
 * }</pre>
 *
 * <p>Время не идёт: партнёр «думает» четыре секунды, срок ответа — две, и клиент сразу получает
 * {@link HttpTimeoutException} — как у клиента из JDK, его Boot берёт, когда другого в проекте нет. Прошедшее время можно
 * отдать своим часам — {@link #waiting}. Молчание, каким его видит другой клиент, —
 * {@code Answer.broken(new SocketTimeoutException(…))}.
 */
public final class Partner implements ClientHttpRequestFactoryBuilder<ClientHttpRequestFactory> {

    /**
     * Запрос, который ушёл партнёру.
     *
     * @param connectTimeout срок соединения из настроек; {@code null} — не задан
     * @param readTimeout    срок ответа из настроек; {@code null} — не задан
     */
    public record Call(HttpMethod method, URI uri, HttpHeaders headers, String body, Duration connectTimeout, Duration readTimeout) {
        public String header(String name) { return headers.getFirst(name); }
        public String path() { return uri.getPath(); }
    }

    /** Ответ партнёра. */
    public static final class Answer {
        private final int status;
        private final HttpHeaders headers = new HttpHeaders();
        private final byte[] body;
        private final IOException failure;
        private Duration delay = Duration.ZERO;

        private Answer(int status, String body, IOException failure) {
            this.status = status;
            this.body = body.getBytes(StandardCharsets.UTF_8);
            this.failure = failure;
        }

        public static Answer json(int status, String body) { return status(status, body, MediaType.APPLICATION_JSON); }

        public static Answer status(int status) { return new Answer(status, "", null); }

        public static Answer status(int status, String body, MediaType type) {
            Answer answer = new Answer(status, body, null);
            answer.headers.setContentType(type);
            return answer;
        }

        /** Соединение оборвалось: дошёл запрос или нет — неизвестно. */
        public static Answer broken(IOException failure) { return new Answer(0, "", failure); }

        /** Партнёр молчит. */
        public static Answer silence() { return new Answer(0, "", null).after(Duration.ofDays(1)); }

        /** Сколько партнёр думает. */
        public Answer after(Duration delay) {
            this.delay = delay;
            return this;
        }

        public Answer header(String name, String value) {
            headers.add(name, value);
            return this;
        }
    }

    private final Map<String, Function<Call, Answer>> hosts = new LinkedHashMap<>();
    private final List<Call> calls = new ArrayList<>();
    private Consumer<Duration> waiting = passed -> {};

    /** Партнёр на этом хосте: как отвечает на запрос. */
    public Partner on(String host, Function<Call, Answer> behaviour) {
        hosts.put(host, behaviour);
        return this;
    }

    /** Куда отдать прошедшее ожидание — например, подвинуть часы проверки. */
    public Partner waiting(Consumer<Duration> waiting) {
        this.waiting = waiting;
        return this;
    }

    /** Все запросы, по порядку. */
    public synchronized List<Call> calls() { return List.copyOf(calls); }

    public synchronized List<Call> calls(String host) {
        return calls.stream().filter(call -> host.equals(call.uri().getHost())).toList();
    }

    @Override
    public ClientHttpRequestFactory build(HttpClientSettings settings) {
        HttpClientSettings known = settings == null ? HttpClientSettings.defaults() : settings;
        return (uri, method) -> new MockClientHttpRequest(method, uri) {
            @Override
            protected ClientHttpResponse executeInternal() throws IOException {
                HttpHeaders headers = new HttpHeaders();
                headers.putAll(getHeaders());
                return exchange(new Call(getMethod(), getURI(), headers, getBodyAsString(StandardCharsets.UTF_8),
                        known.connectTimeout(), known.readTimeout()));
            }
        };
    }

    private ClientHttpResponse exchange(Call call) throws IOException {
        Function<Call, Answer> behaviour;
        synchronized (this) {
            calls.add(call);
            behaviour = hosts.get(String.valueOf(call.uri().getHost()));
        }
        if (behaviour == null) {
            throw new java.net.UnknownHostException(call.uri().getHost());
        }
        Answer answer = behaviour.apply(call);
        if (call.readTimeout() != null && answer.delay.compareTo(call.readTimeout()) > 0) {
            waiting.accept(call.readTimeout());
            throw new HttpTimeoutException("Read timed out");
        }
        if (answer.delay.compareTo(Duration.ofDays(1)) >= 0) {
            throw new AssertionError("Партнёр молчит, а срок ответа у клиента не задан: " + call.method() + " " + call.uri()
                    + " — запрос ждал бы вечно");
        }
        waiting.accept(answer.delay);
        if (answer.failure != null) {
            throw answer.failure;
        }
        MockClientHttpResponse response = new MockClientHttpResponse(answer.body, HttpStatusCode.valueOf(answer.status));
        response.getHeaders().putAll(answer.headers);
        return response;
    }
}
