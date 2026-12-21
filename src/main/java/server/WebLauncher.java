// WebLauncher: starts the app. It runs Tomcat inside this program, reachable only from this
// computer, and opens the pages in their own window (Edge app mode), like a desktop app.
// Run it from IntelliJ (right-click -> Run 'WebLauncher.main()') or as the installed SoloGrinding app.
// A tray icon (bottom right) has Open and Quit. Starting it a second time only opens the window.
//
// This main() only STARTS Tomcat. After that Tomcat calls the servlets' doGet/doPost itself.
package server;

import java.awt.Desktop;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.Toolkit;
import java.awt.TrayIcon;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.JOptionPane;

import org.apache.catalina.Context;
import org.apache.catalina.WebResourceRoot;
import org.apache.catalina.startup.Tomcat;
import org.apache.catalina.webresources.DirResourceSet;
import org.apache.catalina.webresources.JarResourceSet;
import org.apache.catalina.webresources.StandardRoot;

import util.DBManager;

public class WebLauncher {

    private static final int PORT = Integer.getInteger("port", 47821); // an uncommon port, so it rarely clashes
    private static final String URL = "http://127.0.0.1:" + PORT + "/"; // not localhost: Windows tries IPv6 first, ~0.2 s per connection

    public static void main(String[] args) throws Exception {
        if (!portFree()) { // already running: just show it
            openWindow();
            return;
        }
        Files.createDirectories(DBManager.dataDir());

        Tomcat tomcat = new Tomcat();
        tomcat.setPort(PORT);
        tomcat.setBaseDir(DBManager.dataDir().resolve("tomcat").toString()); // Tomcat's work files
        tomcat.getConnector().setProperty("address", "127.0.0.1"); // other computers cannot connect

        // In IntelliJ the code is target/classes and the web folder src/main/webapp.
        // In the installed app the code is solo-grinding.jar and the web folder "webapp" next to it.
        Path code = Path.of(WebLauncher.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        boolean installed = Files.isRegularFile(code);
        File webappDir = installed ? code.resolveSibling("webapp").toFile() : new File("src/main/webapp");
        Context context = tomcat.addWebapp("", webappDir.getAbsolutePath());

        // Show our compiled classes to Tomcat as WEB-INF/classes so it finds the @WebServlet classes.
        WebResourceRoot resources = new StandardRoot(context);
        resources.addPreResources(installed
                ? new JarResourceSet(resources, "/WEB-INF/classes", code.toString(), "/")
                : new DirResourceSet(resources, "/WEB-INF/classes", code.toString(), "/"));
        context.setResources(resources);

        tomcat.start();
        if (!context.getState().isAvailable()) { // e.g. the database could not be opened
            JOptionPane.showMessageDialog(null, "Solo Grinding could not start. Details are in "
                    + DBManager.dataDir().resolve("tomcat"), "Solo Grinding", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
        System.out.println("Solo Grinding: " + URL + "   (admin / admin123), data in " + DBManager.dataDir());
        addTrayIcon(tomcat, webappDir);
        openWindow();
        tomcat.getServer().await(); // keep running until Quit
    }

    private static boolean portFree() {
        try (ServerSocket s = new ServerSocket(PORT, 1, InetAddress.getLoopbackAddress())) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Edge in app mode looks like its own program; any other browser is the fallback. */
    private static void openWindow() throws Exception {
        try {
            if (new ProcessBuilder("cmd", "/c", "start", "", "msedge", "--app=" + URL).start().waitFor() == 0) return;
        } catch (IOException notWindows) {
            // fall through
        }
        if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(new URI(URL));
    }

    private static void addTrayIcon(Tomcat tomcat, File webappDir) throws Exception {
        if (!SystemTray.isSupported()) return;
        PopupMenu menu = new PopupMenu();
        MenuItem open = new MenuItem("Open");
        open.addActionListener(e -> { try { openWindow(); } catch (Exception ignored) { } });
        MenuItem quit = new MenuItem("Quit");
        quit.addActionListener(e -> {
            try { tomcat.stop(); tomcat.destroy(); } catch (Exception ignored) { }
            System.exit(0);
        });
        menu.add(open);
        menu.add(quit);
        TrayIcon icon = new TrayIcon(Toolkit.getDefaultToolkit().getImage(new File(webappDir, "scene/icon.png").getPath()),
                "Solo Grinding", menu);
        icon.setImageAutoSize(true);
        icon.addActionListener(open.getActionListeners()[0]); // double-click opens
        SystemTray.getSystemTray().add(icon);
    }
}
