package com.learning.library.ui;

import com.learning.library.repository.BookRepository;
import com.learning.library.repository.LoanRepository;
import com.learning.library.repository.PatronRepository;
import com.learning.library.service.BookService;
import com.learning.library.service.LendingDesk;
import com.learning.library.service.PatronService;
import java.io.IOException;
import java.time.Clock;
import java.util.Scanner;
import java.util.logging.FileHandler;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        Clock clock = Clock.systemDefaultZone();
        BookService books = new BookService(new BookRepository(), clock);
        PatronService patrons = new PatronService(new PatronRepository());
        LendingDesk desk = new LendingDesk(books, patrons, new LoanRepository(), clock);
        Logger logger = Logger.getAnonymousLogger();
        FileHandler logFile = openLog(logger);
        try {
            new LibraryConsole(new Scanner(System.in), System.out, books, patrons, desk, logger).run();
        } finally {
            if (logFile != null) {
                logFile.close();
            }
        }
    }

    private static FileHandler openLog(Logger logger) {
        try {
            FileHandler file = new FileHandler("application.log", true);
            file.setFormatter(new SimpleFormatter());
            logger.addHandler(file);
            logger.setUseParentHandlers(false);
            return file;
        } catch (IOException | SecurityException unavailable) {
            System.err.println("Cannot write application.log. Logging to the console instead.");
            return null;
        }
    }
}
