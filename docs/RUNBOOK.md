# PulseGuard Runbook

Operational guide for the alerts sent by PulseGuard on the OVHcloud VPS.
Every alert tells you **which check failed**. Find that check below and follow the steps.

> **Golden rules**
> 1. Acknowledge the alert first (tell the team you are on it), investigate second.
> 2. Change one thing at a time and write down what you did (see the [incident log](#incident-log-template)).
> 3. If you are not sure a command is safe, stop and escalate.

---

## 1. Quick reference

| Item | Value |
|---|---|
| Server | `ovh-vps-1` (OVHcloud VPS) |
| Access | `ssh <user>@<server-ip>` (key based) |
| PulseGuard service | `systemctl status pulseguard` |
| PulseGuard logs | `journalctl -u pulseguard -n 100 --no-pager` |
| PulseGuard config | `/etc/pulseguard/pulseguard.properties` |
| OVHcloud control panel | OVHcloud Control Panel → Bare Metal Cloud → Virtual Private Servers → your VPS |
| Who responds | The server owner, notified through the Telegram / Discord / Slack channel set up in PulseGuard |
| Escalation: provider side | Host down, network or hardware problem → open a ticket with OVHcloud support from the Control Panel (Help & support) |
| Escalation: application side | Cannot fix it within 30 minutes → bring in the owner of that application |

> Personal contact details (phone numbers, private chat links) are deliberately **not** stored in this public repository. Keep them in your private notes or password manager.

## 2. Severity and response time

| Level | Meaning | Respond within |
|---|---|---|
| 🔴 **CRITICAL** | Something is down or about to be (service stopped, disk > 90 %, port unreachable) | 15 minutes |
| 🟡 **WARN** | Degraded or trending toward a problem (disk > 80 %, slow response, high load) | Same working day |
| 🔁 **STILL …** | Reminder: the problem is still open | Treat as the original level |
| ✅ **RECOVERED** | The check is healthy again | Verify, then close the incident |

## 3. First 5 minutes (any alert)

```bash
ssh <user>@<server-ip>            # can you connect at all? if not -> section 10
uptime                            # load and how long the server has been up (unexpected reboot?)
df -h                             # disk space
free -h                           # memory
systemctl --failed                # every failed unit at a glance
journalctl -p err -n 50 --no-pager   # recent errors
```

Then jump to the section that matches the check name in the alert.

---

## 4. `service:<name>` — a systemd service is not active

**Meaning:** `systemctl is-active <name>` did not return `active`.
**Impact:** the application behind that service is unavailable.

**Diagnose**
```bash
systemctl status <name> --no-pager
journalctl -u <name> -n 100 --no-pager      # why did it stop?
journalctl -k | grep -i -E "killed process|out of memory"   # killed by the OOM killer?
df -h                                       # a full disk is a very common hidden cause
```

**Fix**
1. Validate the configuration if the service supports it, e.g. `nginx -t`, `apachectl configtest`.
2. Restart: `sudo systemctl restart <name>`.
3. If it keeps failing, read the log from step *Diagnose* and fix the root cause (bad config change, missing file, port already in use: `ss -tlnp | grep :<port>`).
4. Roll back the last change (config, deploy, package update) if the failure started right after it.

**Verify:** `systemctl is-active <name>` prints `active`; PulseGuard sends ✅ RECOVERED within one interval.
**Escalate if:** the service fails again within 10 minutes of a restart, or the log shows data corruption.

---

## 5. `tcp:<name>` — a port is not reachable

**Meaning:** PulseGuard could not open a TCP connection to `host:port` (database, SSH, cache, ...).

**Diagnose**
```bash
ss -tlnp | grep :<port>              # is anything listening?
systemctl status <related-service>   # is the service running? (see section 4)
sudo ufw status verbose              # local firewall (or: sudo iptables -L -n)
nc -vz <host> <port>                 # test from the server itself
```

**Fix**
- Nothing listening → start/restart the service (section 4).
- Listening only on `127.0.0.1` but clients need it from outside → check the service's `bind-address` setting.
- Firewall rule missing → fix the rule. If you use the OVHcloud network firewall, also check it in the control panel.
- Too many connections (e.g. MySQL `Too many connections`) → find the heavy clients and restart them, then raise the limit if needed.

**Verify:** `nc -vz <host> <port>` succeeds and the alert recovers.

---

## 6. `http:<name>` — website or API check failing

**Meaning:** the URL returned HTTP 400 or higher, timed out, or (🟡) answered too slowly.

**Diagnose**
```bash
curl -I -v --max-time 10 <url>                                  # status, headers, timing
journalctl -u nginx -n 100 --no-pager                            # or your web server / app
tail -n 100 /var/log/nginx/error.log
echo | openssl s_client -connect <host>:443 -servername <host> 2>/dev/null | openssl x509 -noout -dates   # certificate expiry
dig +short <host>                                                # does DNS point to this server?
```

**Fix by symptom**
| Symptom | Likely cause | Action |
|---|---|---|
| `502` / `503` | App behind the proxy is down | Restart the app service (section 4) |
| `504` / timeout | App overloaded or stuck | Check load (section 9), restart the app |
| TLS / certificate error | Expired certificate | Renew it (e.g. `sudo certbot renew`), reload the web server |
| `404` on a URL that worked | Bad deploy | Roll back the last deployment |
| Connection refused | Web server down | Section 4 and section 5 |
| 🟡 slow response | Load, slow database, disk I/O | Sections 9 and 7 |

**Verify:** `curl -I <url>` returns 2xx/3xx quickly and the alert recovers.

---

## 7. `disk:<path>` — filesystem is filling up

**Meaning:** usage crossed the warn (default 80 %) or critical (default 90 %) threshold.
**Impact:** at 100 % databases and services crash and may corrupt data. **Act before it fills.**

**Diagnose**
```bash
df -h                                                  # which filesystem?
sudo du -xh / --max-depth=1 2>/dev/null | sort -h | tail -n 15      # biggest top-level directories
sudo find / -xdev -type f -size +500M -exec ls -lh {} \; 2>/dev/null   # very large files
sudo lsof +L1 | head                                   # deleted files still held open by a process
df -i                                                  # inodes exhausted? (disk looks free but writes fail)
```

**Safe clean-ups (in this order)**
```bash
sudo journalctl --vacuum-size=200M          # shrink systemd journal
sudo apt-get clean                          # package cache (Debian/Ubuntu)
sudo logrotate -f /etc/logrotate.conf       # force log rotation
docker system df                            # if Docker is used: see what is taking space
docker image prune                          # unused images (review before running `docker system prune`)
```

**Do NOT** delete files under `/var/lib/mysql`, `/var/lib/docker` or any data directory by hand.

**If a process holds a deleted file** (`lsof +L1`): restart that process to release the space.
**Long-term fix:** add log rotation, move data to a bigger volume, or upgrade the VPS plan / add storage from the OVHcloud control panel.

**Verify:** `df -h` is back under the warn threshold.

---

## 8. `memory` — RAM is running out

**Meaning:** "available" memory is low (thresholds measured on used %, default 80 % / 90 %).
**Impact:** the kernel starts swapping and then kills processes (OOM killer).

**Diagnose**
```bash
free -h
ps aux --sort=-%mem | head -n 10                 # top memory consumers
journalctl -k | grep -i -E "out of memory|killed process"   # has the OOM killer already acted?
systemctl status <suspect-service>
```

**Fix**
1. Restart the service that is leaking memory (`sudo systemctl restart <service>`), then watch if usage climbs again.
2. Check recent deploys or traffic spikes that explain the growth.
3. Tune the application (e.g. JVM `-Xmx`, database buffer sizes, worker counts).
4. If usage is legitimately high, add swap as a stop-gap or upgrade the VPS plan from the OVHcloud control panel.

**Verify:** `free -h` shows healthy "available" memory for at least 30 minutes.
**Escalate if:** the OOM killer keeps stopping a critical service.

---

## 9. `load` — CPU load is high

**Meaning:** the 1-minute load average divided by the number of cores is above the warn (1.5) / critical (3.0) threshold.

**Diagnose**
```bash
uptime
top -o %CPU                    # or htop: who is using the CPU?
vmstat 1 5                     # look at: wa (I/O wait) and st (steal)
iostat -x 1 5                  # disk saturation (package: sysstat)
```

**Reading the numbers**
- High `us`/`sy` → a busy process (runaway job, traffic spike, crypto-miner after a compromise).
- High `wa` → disk is the bottleneck (see section 7, check for huge logs or a heavy database query).
- High `st` (steal) → the physical host is overloaded; if it persists, open a ticket with OVHcloud.

**Fix:** stop or restart the runaway process, reduce traffic (rate limiting), optimise the slow query, or upgrade the plan. If you do not recognise the process eating the CPU, treat it as a **possible compromise** and see section 11.

---

## 10. No alerts at all / the server is unreachable

PulseGuard runs **on** the server, so it cannot warn you when the whole VPS is down. That is why `heartbeat.url` exists: an external service (e.g. healthchecks.io) alerts you when the pings stop.

**If you get a "heartbeat missing" alert from the external service, or SSH does not answer:**

1. Check from your own machine: `ping <server-ip>`, `ssh -v <user>@<server-ip>`.
2. Open the **OVHcloud Control Panel** → your VPS and look at its state (running / stopped / rescue / being installed).
3. Check OVHcloud's public status page and your email for planned maintenance or an incident on their side.
4. Open the **KVM console** from the control panel. It works even when SSH and the network are broken, so you can see a kernel panic, a full disk, or a stuck boot.
5. If the system is frozen: **Reboot** from the control panel. If it does not come back, use **rescue mode** to mount the disk and read the logs (`/var/log`, `journalctl --directory=/mnt/var/log/journal`).
6. If a recent change broke the network or SSH config, fix it from the KVM console or rescue mode.
7. After the VPS is back: check that PulseGuard started (`systemctl status pulseguard`; it is enabled at boot) and that all services recovered.
8. If the problem is on OVHcloud's side or you cannot get the VPS back within 30 minutes, **open a support ticket** and escalate internally.

---

## 11. Suspected compromise (unknown process, unknown logins, sudden traffic)

1. Do **not** reboot yet (it destroys evidence). Note the time and what you saw.
2. `last -a | head`, `sudo journalctl -u ssh --since "1 day ago" | grep -i -E "accepted|failed"`, `ps auxf`, `ss -tulpn`.
3. Take a **snapshot** from the OVHcloud control panel to preserve the state.
4. Rotate SSH keys, passwords and API tokens that were on the server.
5. Escalate to the owner. Rebuilding from a clean image is usually safer than cleaning an infected server.

---

## 12. PulseGuard itself

| Problem | What to do |
|---|---|
| No alerts arrive but you expect some | `sudo systemctl status pulseguard`; `journalctl -u pulseguard -n 100`; run `java -jar /opt/pulseguard/pulseguard.jar --config /etc/pulseguard/pulseguard.properties --test-alert` |
| `Notifier 'telegram' failed` in the logs | Wrong token/chat id, or the bot was never started by you. Re-check the config. |
| Too many alerts (flapping) | Raise `alert.failures.before` (e.g. 3) or the thresholds in the config, then `sudo systemctl restart pulseguard` |
| Add a new service to watch | Add it to `systemd.services` / `tcp.checks` / `http.checks`, restart PulseGuard |
| Verify all checks by hand | `java -jar /opt/pulseguard/pulseguard.jar --config /etc/pulseguard/pulseguard.properties --once` (exit code 0 = OK, 1 = WARN, 2 = CRITICAL) |

---

## 13. Incident log template

Copy this into your notes or ticket for every CRITICAL incident.

```
Incident:      <short title>
Detected:      <date, time, which alert>
Acknowledged:  <who, time>
Impact:        <what was unavailable, for whom>
Root cause:    <what really happened>
Actions:       <step by step, with times>
Resolved:      <time>
Follow-up:     <what will prevent it next time (monitoring, capacity, automation)>
```

## 14. After every incident

- [ ] Alert received RECOVERED and the service is verified by hand
- [ ] Incident log written
- [ ] Root cause fixed, or a follow-up task created
- [ ] Runbook updated if a step was missing or wrong
