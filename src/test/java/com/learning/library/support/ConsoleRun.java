package com.learning.library.support;

import com.learning.library.ui.LibraryConsole;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/** Runs the console against a session fixture, capturing output and log records. */
public final class ConsoleRun {
    public final Lib lib;
    public final List<LogRecord> records = new ArrayList<>();
    private final Logger logger = Logger.getLogger("console-test-" + System.nanoTime());

    public ConsoleRun(Lib lib) {
        this.lib = lib;
        logger.setUseParentHandlers(false);
        logger.setLevel(Level.ALL);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
    }

    // Menu command chunks: each starts and ends at the main menu.
    public static String registerPatron(String first, String last, String type, String phone) {
        return lines("1", "1", first, last, type, phone, "0");
    }

    public static String addBook(String isbn, String title, String author, String year) {
        return lines("2", "1", isbn, title, author, year, "0");
    }

    public static String addCopy(String bookId) {
        return lines("2", "2", bookId, "0");
    }

    public static String checkout(String patronId, String copyId) {
        return lines("3", "1", patronId, copyId, "0");
    }

    public static String returnLoan(String loanId) {
        return lines("3", "2", loanId, "0");
    }

    public static String patronHistory(String patronId) {
        return lines("3", "4", patronId, "0");
    }

    public static String overdue() {
        return lines("3", "5", "0");
    }

    public static String lines(String... values) {
        return String.join("\n", values);
    }

    /** Runs the joined chunks as input and returns the console output. */
    public String run(String... chunks) {
        String script = String.join("\n", chunks);
        if (!script.isEmpty()) {
            script += "\n";
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new LibraryConsole(new Scanner(script), output, lib.books, lib.patrons, lib.desk, logger).run();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    public long count(Level level) {
        return records.stream().filter(record -> record.getLevel().equals(level)).count();
    }

    /** Level, message, parameters, formatted line and stack trace of every record. */
    public String logText() {
        SimpleFormatter formatter = new SimpleFormatter();
        StringBuilder text = new StringBuilder();
        for (LogRecord record : records) {
            text.append(record.getLevel()).append(' ').append(record.getMessage()).append(' ');
            if (record.getParameters() != null) {
                for (Object parameter : record.getParameters()) {
                    text.append(parameter).append(' ');
                }
            }
            text.append(formatter.format(record)).append('\n');
        }
        return text.toString();
    }
}
