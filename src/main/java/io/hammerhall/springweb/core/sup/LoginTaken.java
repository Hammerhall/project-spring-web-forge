package io.hammerhall.springweb.core.sup;

/** Логин уже занят другим оператором. */
public final class LoginTaken extends SupportRefusal {
    private final String login;

    public LoginTaken(String login) {
        super("логин занят: " + login);
        this.login = login;
    }

    public String login() { return login; }
}
