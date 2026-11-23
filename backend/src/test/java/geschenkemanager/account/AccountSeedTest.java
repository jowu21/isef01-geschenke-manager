// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.account;

import static geschenkemanager.testsupport.ProblemAssertions.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import geschenkemanager.GeschenkeManagerApplication;
import geschenkemanager.testsupport.ApiClient;
import geschenkemanager.testsupport.IntegrationTest;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Anmeldung: Die Konten kommen aus den Einstellungen {@code geschenke.accounts[…]} (R.4:
 * vorbereitete Test-Accounts, keine Selbstregistrierung). Ungültige Konten verhindern den Start, damit ein Fehler in
 * der Konfiguration am Server sofort auffällt (QZ-09: Passwörter mindestens 15 Zeichen).
 *
 * <p>Jeder Fall startet die Anwendung ein weiteres Mal, ohne Profil {@code test}, gegen eine eigene, leere Datenbank
 * im selben Container (für Neustart und Passwortwechsel zweimal gegen dieselbe). Die Gegenprobe mit gültigen Konten zeigt, dass ein Fehlstart wirklich an den Konten liegt; die
 * Fehlermeldung muss die Einstellung {@code geschenke.accounts} nennen, damit am Server klar ist, was falsch ist.
 */
@IntegrationTest
@DisplayName("Konten: Prüfung der Konten beim Start")
class AccountSeedTest {

    @Autowired
    PostgreSQLContainer postgres;

    @Autowired
    DataSource dataSource;

    @Test
    @DisplayName("R.4, Gegenprobe: gültige Konten (Passwort genau 15 Zeichen) → Anwendung startet")
    void validAccountsStart() throws Exception {
        try (ConfigurableApplicationContext context =
                start(newDatabase(), account(0, "frieda", "genau15zeichen!", "Startprobe 0"))) {
            assertThat(context.isRunning()).isTrue();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidAccounts")
    @DisplayName("R.4, QZ-09: ungültiges Konto → Anwendung startet nicht, Meldung nennt geschenke.accounts")
    void invalidAccountPreventsStart(String description, List<String> account) throws Exception {
        String database = newDatabase();

        assertThatThrownBy(() -> start(database, account)).hasStackTraceContaining("geschenke.accounts");
    }

    static Stream<Arguments> invalidAccounts() {
        return Stream.of(
                arguments("Passwort mit 14 Zeichen", account(0, "frieda", "nur14zeichen!!", "Startprobe 0")),
                arguments("Passwort mit 129 Zeichen", account(0, "frieda", "p".repeat(129), "Startprobe 0")),
                arguments("Benutzername leer", account(0, "  ", "passwort-mit-genug-zeichen", "Startprobe 0")),
                arguments(
                        "Benutzername mit 65 Zeichen",
                        account(0, "u".repeat(65), "passwort-mit-genug-zeichen", "Startprobe 0")),
                arguments(
                        "Benutzername mit Leerzeichen am Rand",
                        account(0, " frieda", "passwort-mit-genug-zeichen", "Startprobe 0")),
                arguments("Anzeigename fehlt", account(0, "frieda", "passwort-mit-genug-zeichen", null)));
    }

    @Test
    @DisplayName("R.4: doppelter Benutzername → Anwendung startet nicht")
    void duplicateUsernamePreventsStart() throws Exception {
        String database = newDatabase();

        assertThatThrownBy(() -> start(
                        database,
                        account(0, "frieda", "passwort-mit-genug-zeichen", "Startprobe 0"),
                        account(1, "frieda", "anderes-passwort-mit-genug-zeichen", "Startprobe 1")))
                .hasStackTraceContaining("geschenke.accounts");
    }

    @Test
    @DisplayName("R.4, E3.1: zweiter Start gegen dieselbe Datenbank → kein doppeltes Konto, die festen Anlässe bleiben"
            + " je einmal")
    void secondStartKeepsAccountsAndOccasions() throws Exception {
        String database = newDatabase();
        List<String> frieda = account(0, "frieda", "passwort-mit-genug-zeichen", "Startprobe 0");
        start(database, frieda).close();

        try (ConfigurableApplicationContext context = start(database, frieda)) {
            JdbcClient jdbc = JdbcClient.create(context.getBean(DataSource.class));
            assertThat(jdbc.sql("select count(*) from account where username = 'frieda'")
                            .query(Integer.class)
                            .single())
                    .isEqualTo(1);
            assertThat(jdbc.sql("select o.kind from occasion o join account a on a.id = o.account_id"
                                    + " where a.username = 'frieda'")
                            .query(String.class)
                            .list())
                    .containsExactlyInAnyOrder("BIRTHDAY", "CHRISTMAS");
        }
    }

    @Test
    @DisplayName("R.4, QZ-09: geändertes Passwort in den Einstellungen → beim nächsten Start neuer Hash, das alte"
            + " Passwort gilt nicht mehr")
    void changedPasswordIsRehashed() throws Exception {
        String database = newDatabase();
        String oldPassword = "altes-passwort-mit-genug-zeichen";
        String newPassword = "neues-passwort-mit-genug-zeichen";
        start(database, account(0, "frieda", oldPassword, "Startprobe 0")).close();

        try (ConfigurableApplicationContext context =
                start(database, account(0, "frieda", newPassword, "Startprobe 0"))) {
            String hash = JdbcClient.create(context.getBean(DataSource.class))
                    .sql("select password_hash from account where username = 'frieda'")
                    .query(String.class)
                    .single();
            PasswordEncoder encoder = context.getBean(PasswordEncoder.class);
            assertThat(encoder.matches(newPassword, hash))
                    .as("neues Passwort passt")
                    .isTrue();
            assertThat(encoder.matches(oldPassword, hash))
                    .as("altes Passwort passt nicht mehr")
                    .isFalse();
        }
    }

    @Test
    @DisplayName("R.4, QZ-09: Konto steht nicht mehr in den Einstellungen → nach dem nächsten Start keine Anmeldung"
            + " mehr (wie unbekannt); wieder eingetragen geht sie wieder")
    void removedAccountCannotLogIn() throws Exception {
        String database = newDatabase();
        String friedaPassword = "passwort-mit-genug-zeichen";
        String gustavPassword = "gustavs-passwort-mit-genug-zeichen";
        List<String> frieda = account(0, "frieda", friedaPassword, "Startprobe 0");
        List<String> gustav = account(1, "gustav", gustavPassword, "Startprobe 1");
        start(database, frieda, gustav).close();

        try (ConfigurableApplicationContext context = start(database, frieda)) {
            assertProblem(new ApiClient(port(context)).login("gustav", gustavPassword), 401, "BAD_CREDENTIALS");
            assertThat(new ApiClient(port(context))
                            .login("frieda", friedaPassword)
                            .status())
                    .as("frieda steht weiter in den Einstellungen")
                    .isEqualTo(200);
        }
        try (ConfigurableApplicationContext context = start(database, frieda, gustav)) {
            assertThat(new ApiClient(port(context))
                            .login("gustav", gustavPassword)
                            .status())
                    .as("gustav ist wieder eingetragen")
                    .isEqualTo(200);
        }
    }

    // ---------------------------------------------------------------- Hilfen

    /** Port, auf dem die zusätzlich gestartete Anwendung lauscht. */
    private static int port(ConfigurableApplicationContext context) {
        return Integer.parseInt(context.getEnvironment().getRequiredProperty("local.server.port"));
    }

    /** Argumente für ein Konto an Stelle {@code index}; {@code displayName} {@code null} lässt die Einstellung weg. */
    private static List<String> account(int index, String username, String password, String displayName) {
        String prefix = "--geschenke.accounts[" + index + "].";
        List<String> args = new ArrayList<>(List.of(
                prefix + "username=" + username, prefix + "password=" + password, prefix + "test-account=true"));
        if (displayName != null) {
            args.add(prefix + "display-name=" + displayName);
        }
        return args;
    }

    /** Legt im Container eine neue, leere Datenbank an und gibt ihren Namen zurück. */
    private String newDatabase() throws Exception {
        String database = "startprobe_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + database);
        }
        return database;
    }

    /**
     * Startet die Anwendung mit genau diesen Konten (Kommandozeilen-Argumente ersetzen die Liste vollständig) gegen die
     * genannte Datenbank. Der Aufrufer schließt den Kontext.
     */
    @SafeVarargs
    private ConfigurableApplicationContext start(String database, List<String>... accounts) {
        String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);

        List<String> args = new ArrayList<>(List.of(
                "--server.port=0",
                "--spring.docker.compose.enabled=false",
                "--spring.datasource.url=" + url,
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword()));
        for (List<String> account : accounts) {
            args.addAll(account);
        }
        SpringApplication application = new SpringApplication(GeschenkeManagerApplication.class);
        application.addInitializers(
                context -> context.getBeanFactory().registerSingleton("withoutTestSupport", new WithoutTestSupport()));
        return application.run(args.toArray(String[]::new));
    }

    /**
     * Blendet beim zweiten Start die Klassen aus {@code testsupport} aus (zweiter Container, Testuhr, Test-Endpunkte).
     * Spring Boot fragt beim Durchsuchen der Pakete alle Beans dieses Typs, ob eine Klasse übergangen werden soll.
     */
    static final class WithoutTestSupport extends TypeExcludeFilter {

        @Override
        public boolean match(MetadataReader reader, MetadataReaderFactory factory) {
            return reader.getClassMetadata().getClassName().startsWith("geschenkemanager.testsupport.");
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof WithoutTestSupport;
        }

        @Override
        public int hashCode() {
            return WithoutTestSupport.class.hashCode();
        }
    }
}
