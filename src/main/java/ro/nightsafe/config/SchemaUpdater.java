package ro.nightsafe.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ro.nightsafe.model.TipDeclansare;
import ro.nightsafe.model.SursaSesizare;
import ro.nightsafe.model.TipPericol;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Keeps PostgreSQL enum CHECK constraints in sync with the Java enums.
 * Hibernate's ddl-auto=update never updates them, so a new enum value would otherwise be rejected.
 */
@Component
@Order(0)
public class SchemaUpdater implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaUpdater.class);

    private final JdbcTemplate jdbc;

    public SchemaUpdater(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        syncEnumCheck("alerte_sos", "tip_declansare", TipDeclansare.values());
        syncEnumCheck("sesizari_pericole", "tip_pericol", TipPericol.values());
        syncEnumCheck("sesizari_pericole", "sursa", SursaSesizare.values());
    }

    private void syncEnumCheck(String table, String column, Enum<?>[] values) {
        try {
            List<String> constraints = jdbc.queryForList(
                    "SELECT conname FROM pg_constraint "
                            + "WHERE conrelid = ?::regclass AND contype = 'c' "
                            + "AND pg_get_constraintdef(oid) LIKE ?",
                    String.class, table, "%" + column + "%");

            String allowed = Arrays.stream(values)
                    .map(value -> "'" + value.name() + "'")
                    .collect(Collectors.joining(", "));

            for (String name : constraints) {
                jdbc.execute("ALTER TABLE " + table + " DROP CONSTRAINT \"" + name + "\"");
            }
            jdbc.execute("ALTER TABLE " + table + " ADD CONSTRAINT " + table + "_" + column + "_check "
                    + "CHECK (" + column + " IN (" + allowed + "))");
        } catch (Exception e) {
            // Not PostgreSQL (for example the optional H2 profile): nothing to fix there.
            log.debug("Enum check constraint for {}.{} not updated: {}", table, column, e.getMessage());
        }
    }
}
