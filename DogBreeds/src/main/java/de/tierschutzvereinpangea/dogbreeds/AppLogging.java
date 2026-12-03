package de.tierschutzvereinpangea.dogbreeds;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.logging.ConsoleHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** Configures one-line application logs for Docker and local execution. */
final class AppLogging {
    private static final String LOGGER_NAME = AppLogging.class.getPackageName();
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter
            .ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
            .withZone(ZoneId.systemDefault());
    private static boolean configured;

    private AppLogging() {
    }

    static synchronized void configure() {
        if (configured) {
            return;
        }

        String configuredLevel = System.getenv().getOrDefault("DOGBREEDS_LOG_LEVEL", "INFO")
                .trim().toUpperCase(Locale.ROOT);
        Level level;
        try {
            level = Level.parse(configuredLevel);
        } catch (IllegalArgumentException e) {
            level = Level.INFO;
        }

        Logger logger = Logger.getLogger(LOGGER_NAME);
        logger.setUseParentHandlers(false);
        logger.setLevel(level);
        ConsoleHandler handler = new ConsoleHandler();
        handler.setLevel(level);
        handler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                StringBuilder line = new StringBuilder()
                        .append(TIMESTAMP.format(record.getInstant()))
                        .append(' ').append(record.getLevel().getName())
                        .append(' ').append(record.getLoggerName())
                        .append(" - ").append(formatMessage(record))
                        .append(System.lineSeparator());
                if (record.getThrown() != null) {
                    StringWriter stackTrace = new StringWriter();
                    record.getThrown().printStackTrace(new PrintWriter(stackTrace));
                    line.append(stackTrace);
                }
                return line.toString();
            }
        });
        logger.addHandler(handler);
        configured = true;

        if (!configuredLevel.equals(level.getName())) {
            logger.warning("Ungueltiger DOGBREEDS_LOG_LEVEL '" + configuredLevel
                    + "'; verwende INFO");
        }
    }
}
