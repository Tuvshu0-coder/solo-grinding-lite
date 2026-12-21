// AppStartup: Tomcat calls this once when the site starts. It makes sure the database has its
// tables and starting data (service.DbSetup), so a fresh copy of the project just works.
package servlet;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import service.DbSetup;

@WebListener
public class AppStartup implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent event) {
        // ?v=... on the CSS and JS links changes on every start, so browsers fetch the new files
        // instead of showing an old cached copy.
        event.getServletContext().setAttribute("v", Long.toString(System.currentTimeMillis(), 36));
        try {
            DbSetup.ensure();
        } catch (Exception e) {
            throw new IllegalStateException("Could not prepare the database", e);
        }
    }
}
