package ro.nightsafe.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Opens NightSafe in its own app window (Edge or Chrome "app mode": no tabs, no address bar)
 * as soon as the server is ready. Disable with nightsafe.desktop-window.enabled=false.
 */
@Component
public class DesktopWindowLauncher {

    private static final Logger log = LoggerFactory.getLogger(DesktopWindowLauncher.class);
    private static final String WINDOW_SIZE = "--window-size=1280,820";

    @Value("${nightsafe.desktop-window.enabled:false}")
    private boolean enabled;

    @Value("${server.port:8080}")
    private int port;

    @EventListener(ApplicationReadyEvent.class)
    public void openWindow() {
        if (!enabled) {
            return;
        }
        String url = "http://localhost:" + port + "/login.html";
        for (List<String> command : candidateCommands(url)) {
            try {
                new ProcessBuilder(command).start();
                log.info("NightSafe window opened ({})", command.get(0));
                return;
            } catch (IOException e) {
                log.debug("Could not start {}: {}", command.get(0), e.getMessage());
            }
        }
        log.info("Open NightSafe in a browser: {}", url);
    }

    /** Browser commands to try, in order, for the current operating system. */
    private static List<List<String>> candidateCommands(String url) {
        String os = System.getProperty("os.name", "").toLowerCase();
        // A separate profile makes the window open at the right size even if the browser is already running.
        String profile = "--user-data-dir=" + Path.of(System.getProperty("java.io.tmpdir"), "nightsafe-window");
        List<String> appArgs = List.of("--app=" + url, WINDOW_SIZE, profile, "--no-first-run");
        List<List<String>> commands = new ArrayList<>();

        if (os.contains("win")) {
            String programFiles = System.getenv().getOrDefault("ProgramFiles", "C:\\Program Files");
            String programFilesX86 = System.getenv().getOrDefault("ProgramFiles(x86)", "C:\\Program Files (x86)");
            String localAppData = System.getenv().getOrDefault("LOCALAPPDATA", "");
            addIfExists(commands, programFilesX86 + "\\Microsoft\\Edge\\Application\\msedge.exe", appArgs);
            addIfExists(commands, programFiles + "\\Microsoft\\Edge\\Application\\msedge.exe", appArgs);
            addIfExists(commands, programFiles + "\\Google\\Chrome\\Application\\chrome.exe", appArgs);
            addIfExists(commands, localAppData + "\\Google\\Chrome\\Application\\chrome.exe", appArgs);
        } else if (os.contains("mac")) {
            addIfExists(commands, "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome", appArgs);
            addIfExists(commands, "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge", appArgs);
            commands.add(List.of("open", url));
        } else {
            for (String browser : List.of("google-chrome", "chromium", "chromium-browser", "microsoft-edge")) {
                commands.add(with(browser, appArgs));
            }
            commands.add(List.of("xdg-open", url));
        }
        return commands;
    }

    private static void addIfExists(List<List<String>> commands, String executable, List<String> args) {
        if (new File(executable).isFile()) {
            commands.add(with(executable, args));
        }
    }

    private static List<String> with(String executable, List<String> args) {
        List<String> command = new ArrayList<>();
        command.add(executable);
        command.addAll(args);
        return command;
    }
}
