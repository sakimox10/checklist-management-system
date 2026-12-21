package com.checklist.util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/** Sets the asset version used to bust browser caches of app.css / app.js after each deploy, and checks the database once at startup. */
@WebListener
public class AppStartupListener implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent e) {
        e.getServletContext().setAttribute("assetVersion", Long.toString(System.currentTimeMillis(), 36));
        try { SchemaCheck.status(); } catch (Throwable ignored) { }
        // Calls cut off by a restart go back to "Waiting for AI" (checked in the background so startup isn't slowed)
        Thread t = new Thread(() -> {
            try { if (SchemaCheck.status().ok) com.checklist.ai.CallProcessor.resumeAfterRestart(); } catch (Throwable ignored) { }
        }, "cms-call-resume");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void contextDestroyed(ServletContextEvent e) {
        com.checklist.ai.CallProcessor.shutdown();
        com.checklist.service.AlertService.shutdown();
    }
}
