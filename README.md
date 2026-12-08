![PulseGuard](img.png)

# PulseGuard 💓

Lightweight health monitor for your Linux VPS, written in Java with **zero dependencies**. It watches your services, disk, memory and load, sends you an alert on Telegram / Discord / Slack when something breaks, and comes with a ready-to-use **runbook** that tells you what to do next.

## Features

- High performance (runs happily with `-Xmx64m` as a systemd service)
- Checks **systemd services**, **disk space**, **memory**, **CPU load**, **TCP ports** and **HTTP endpoints**
- Alerts to **Telegram**, **Discord** and **Slack** (use any combination)
- Smart alerting: no flapping noise, reminders while a problem stays open, and a recovery message when it is fixed
- All events of one check cycle are bundled in a single message
- Dead man's switch (`heartbeat.url`) so you also know when the **whole VPS** is down
- Secrets can come from environment variables (`env:NAME`)
- One-shot mode (`--once`) with exit codes, perfect for scripts and CI
- Includes an operational [**runbook**](docs/RUNBOOK.md) for every alert

## Documentation

- **Runbook (what to do when an alert fires):** [`docs/RUNBOOK.md`](docs/RUNBOOK.md)
- **All configuration options:** [`pulseguard.properties.example`](pulseguard.properties.example)

## Requirements

- Java 17 or newer
- Maven 3.8+ (to build)
- A Linux server with systemd (the memory, load and systemd checks target Linux)
- ***(OPTIONAL)*** A Telegram bot, a Discord/Slack webhook, and a [healthchecks.io](https://healthchecks.io)-style URL for the heartbeat

## Installation

### 1. Build

```bash
git clone https://github.com/ifvty/PulseGuard.git
cd PulseGuard
mvn clean package
```

The jar is generated at `target/pulseguard.jar`.

### 2. Try it locally

```bash
cp pulseguard.properties.example pulseguard.properties
java -jar target/pulseguard.jar --config pulseguard.properties --once
```

### 3. Deploy on the VPS (systemd)

```bash
# on the server
sudo useradd --system --no-create-home --shell /usr/sbin/nologin pulseguard
sudo mkdir -p /opt/pulseguard /etc/pulseguard

# copy the files from your machine (scp), then:
sudo cp pulseguard.jar /opt/pulseguard/
sudo cp pulseguard.properties /etc/pulseguard/
sudo chmod 640 /etc/pulseguard/pulseguard.properties
sudo chown root:pulseguard /etc/pulseguard/pulseguard.properties
sudo cp pulseguard.service /etc/systemd/system/

sudo systemctl daemon-reload
sudo systemctl enable --now pulseguard
journalctl -u pulseguard -f
```

Send a test message to confirm your notifier works:

```bash
java -jar /opt/pulseguard/pulseguard.jar --config /etc/pulseguard/pulseguard.properties --test-alert
```

## Usage/Examples

### Configuration

```properties
host.name=ovh-vps-1
interval.seconds=60
alert.failures.before=2

disk.paths=/
disk.warn=80
disk.critical=90

systemd.services=ssh,nginx,mysql
tcp.checks=mysql@127.0.0.1:3306
http.checks=website@https://example.com

notify.telegram.token=env:PULSEGUARD_TG_TOKEN
notify.telegram.chatId=123456789
heartbeat.url=https://hc-ping.com/your-uuid
```

### Command line

| Option | Description |
|---|---|
| `--config <file>` | Path to the properties file (or env `PULSEGUARD_CONFIG`) |
| `--once` | Run all checks once, print a report and exit (0 = OK, 1 = WARN, 2 = CRITICAL) |
| `--test-alert` | Send a test message to the configured notifiers |

### Example report

```
=== PulseGuard report: ovh-vps-1 ===
  [OK  ] disk:/            / is 41.3% used (23.5 GB free of 40.0 GB)
  [OK  ] memory            memory is 52.3% used (1.9 GB available of 3.9 GB)
  [OK  ] load              load average 0.22 on 2 core(s) (0.11 per core)
  [OK  ] service:nginx     nginx is active
  [CRIT] service:mysql     mysql is failed
  [OK  ] http:website      website returned HTTP 200 in 105 ms

Overall: CRITICAL
```

### Example alert

```
🚨 PulseGuard - ovh-vps-1 needs attention
🔴 CRITICAL  service:mysql - mysql is failed
```

## How alerting works

| Situation | What you get |
|---|---|
| Check fails for the first time | Nothing yet (waits for `alert.failures.before` failed cycles in a row) |
| Still failing after that | One alert |
| WARN becomes CRITICAL | An update message |
| Still broken after `alert.reminder.minutes` | A reminder (`STILL CRITICAL ... for 2h 5m`) |
| Healthy again | `RECOVERED` (with how long it was down) |

## Project Structure

```
com.pulseguard
├── Main                       CLI entry point
├── check/                     DiskCheck, MemoryCheck, LoadCheck, SystemdCheck, TcpCheck, HttpCheck, CheckFactory
├── alert/                     AlertManager + Telegram / Discord / Slack / Console notifiers
├── monitor/HealthMonitor      Scheduler: run checks, alert, heartbeat
├── report/TextReport          Output of --once
├── config/Config              Typed .properties reader (supports env:NAME)
└── model/                     Status, CheckResult
```

## Contributing

Contributions are welcome! To add a new check, implement the `Check` interface and register it in `CheckFactory`. To add a new alert channel, implement `Notifier` and register it in `Notifiers`.

## License

[![MIT License](https://img.shields.io/badge/License-MIT-green.svg)](https://choosealicense.com/licenses/mit/)
