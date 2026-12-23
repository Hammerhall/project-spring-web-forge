package io.hammerhall.springweb.core.air;

import io.hammerhall.springweb.core.CallLog;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.i18n.LocaleContextHolder;

/**
 * Три службы, из ответов которых собирают сводку экипажу: расписание, погода на маршруте и загрузка салона. Друг о друге
 * не знают, вызывать их можно из любого потока. Каждая думает столько, сколько решат её ворота ({@link Gate}); поток,
 * который ждёт службу, можно прервать — вызов сразу кончится {@link CrewServiceDown}.
 *
 * <p>Службы старые и берут своё у потока, в котором их вызвали: погода — язык ({@link LocaleContextHolder}), загрузка —
 * номер обращения ({@link CallNumber}).
 */
public final class CrewServices {

    /** Сколько служба думает — решает проверка: вызов проходит ворота до ответа. {@code CrewServiceDown} из ворот — сбой службы. */
    @FunctionalInterface
    public interface Gate {
        void pass(String service) throws InterruptedException;

        /** Без задержки. */
        Gate OPEN = service -> {};
    }

    private record Text(String russian, String english) {}

    private final Map<Long, Text> weather = new ConcurrentHashMap<>();
    private final CallLog log;
    private final Flights flights;
    private final Seating seating;
    private final Gate gate;

    public CrewServices(CallLog log, Flights flights, Seating seating, Gate gate) {
        this.log = log;
        this.flights = flights;
        this.seating = seating;
        this.gate = gate;
    }

    /** Для проверки: погода на маршруте рейса, на двух языках. */
    public CrewServices weather(long flight, String russian, String english) {
        weather.put(flight, new Text(russian, english));
        return this;
    }

    /** Рейс из расписания. Ворота — {@code schedule}. Нет рейса — {@link FlightNotFound}. Журнал: {@code flight <номер>}. */
    public Flight schedule(long flight) {
        wait("schedule");
        return flights.flight(flight);
    }

    /**
     * Погода на маршруте рейса: по-русски, если у потока русский язык, иначе по-английски. Ворота — {@code weather}.
     * Журнал: {@code crew-weather <рейс> <язык>}.
     */
    public String weather(long flight) {
        Locale locale = LocaleContextHolder.getLocale();
        log.add("crew-weather " + flight + " " + locale.toLanguageTag());
        wait("weather");
        Text text = weather.get(flight);
        if (text == null) {
            throw new CrewServiceDown("weather", "нет сводки по маршруту рейса " + flight);
        }
        return "ru".equals(locale.getLanguage()) ? text.russian() : text.english();
    }

    /**
     * Сколько пассажиров зарегистрировано на рейс. Без номера обращения служба не отвечает — {@link CrewServiceDown}.
     * Ворота — {@code load}. Журнал: {@code crew-load <рейс> <номер обращения>}.
     */
    public int onBoard(long flight) {
        String call = CallNumber.current();
        log.add("crew-load " + flight + " " + call);
        if (call == null) {
            throw new CrewServiceDown("load", "обращение без номера");
        }
        wait("load");
        return seating.occupied(flight).size();
    }

    private void wait(String service) {
        try {
            gate.pass(service);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CrewServiceDown(service, "ожидание прервано");
        }
    }
}
