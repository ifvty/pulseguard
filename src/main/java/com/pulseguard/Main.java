package com.pulseguard;

import com.pulseguard.alert.AlertManager;
import com.pulseguard.alert.ConsoleNotifier;
import com.pulseguard.alert.Notifier;
import com.pulseguard.alert.Notifiers;
import com.pulseguard.check.Check;
import com.pulseguard.check.CheckFactory;
import com.pulseguard.config.Config;
import com.pulseguard.model.CheckResult;
import com.pulseguard.model.Status;
import com.pulseguard.monitor.HealthMonitor;
import com.pulseguard.report.TextReport;
import com.pulseguard.util.Log;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * PulseGuard entry point.
 *
 * <pre>
 * java -jar pulseguard.jar [--config FILE] [--once | --test-alert]
 * </pre>
 * Exit codes for --once: 0 = all OK, 1 = warning, 2 = critical. 3 = bad usage or configuration.
 */
public class Main {

    public static void main(String[] args) {
        String configPath = System.getenv().getOrDefault("PULSEGUARD_CONFIG", "pulseguard.properties");
        boolean once = false;
        boolean testAlert = false;

        try {
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--config" -> configPath = args[++i];
                    case "--once" -> once = true;
                    case "--test-alert" -> testAlert = true;
                    case "-h", "--help" -> {
                        usage();
                        return;
                    }
                    default -> {
                        System.err.println("Unknown option: " + args[i]);
                        usage();
                        System.exit(3);
                    }
                }
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            System.err.println("Missing value for the last option.");
            usage();
            System.exit(3);
        }

        Path file = Path.of(configPath);
        if (!Files.isReadable(file)) {
            System.err.println("Config file not found: " + file.toAbsolutePath());
            System.err.println("Copy pulseguard.properties.example to pulseguard.properties and edit it.");
            System.exit(3);
        }

        try {
            Config config = Config.load(file);
            String host = config.get("host.name", hostName());

            List<Check> checks = CheckFactory.fromConfig(config);
            List<Notifier> notifiers = Notifiers.fromConfig(config);
            if (notifiers.isEmpty()) {
                Log.warn("No notifier configured: alerts will only be printed to the log.");
                notifiers = List.of(new ConsoleNotifier());
            }

            AlertManager alerts = new AlertManager(
                    notifiers,
                    host,
                    config.getInt("alert.failures.before", 2),
                    Duration.ofMinutes(config.getInt("alert.reminder.minutes", 60)),
                    Clock.systemUTC());
            HealthMonitor monitor = new HealthMonitor(checks, alerts, config.get("heartbeat.url"));

            if (testAlert) {
                alerts.dispatch("🧪 PulseGuard test alert from " + host,
                        "If you can read this, your notifier is configured correctly.");
                return;
            }

            if (once) {
                List<CheckResult> results = monitor.runOnce();
                System.out.print(TextReport.format(host, results));
                Status worst = TextReport.worst(results);
                System.exit(worst == Status.OK ? 0 : worst == Status.WARN ? 1 : 2);
                return;
            }

            int interval = Math.max(5, config.getInt("interval.seconds", 60));
            Log.info("PulseGuard started for '" + host + "': " + checks.size() + " checks every " + interval
                    + "s, notifiers: " + notifiers.stream().map(Notifier::name).toList());
            monitor.start(interval);
        } catch (IllegalArgumentException e) {
            System.err.println("Configuration error: " + e.getMessage());
            System.exit(3);
        } catch (IOException e) {
            System.err.println("Cannot read config: " + e.getMessage());
            System.exit(3);
        }
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (IOException e) {
            return "server";
        }
    }

    private static void usage() {
        System.out.println("""
                PulseGuard - lightweight server health monitor

                Usage:
                  java -jar pulseguard.jar [options]

                Options:
                  --config <file>   Path to the .properties file (default: ./pulseguard.properties
                                    or the PULSEGUARD_CONFIG environment variable)
                  --once            Run all checks once, print a report and exit (0=OK, 1=WARN, 2=CRITICAL)
                  --test-alert      Send a test message to the configured notifiers and exit
                  -h, --help        Show this help
                """);
    }
}
