// IntelliJ's catalina.bat run starts this with --tomcat (Node 22+).
// For standalone use: node tools/live-reload.mjs
import { createServer } from 'node:http';
import { existsSync, mkdirSync, readFileSync, readdirSync, watch, writeFileSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const source = join(root, 'src/main/webapp');
const output = join(root, 'target/fixgo-1.0-SNAPSHOT');
const clients = new Set();
const origins = new Set(['http://localhost:8080', 'http://127.0.0.1:8080']);
const port = 35729;

// Each frame subscribes independently. Never resubmit a form on a reload.
function connect(endpoint) {
    const stream = new EventSource(endpoint);
    stream.onmessage = ({ data }) => {
        if (data === 'reload') {
            stream.close();
            location.reload();
            return;
        }
        // Replace rules on the original sheet so relative image URLs keep working.
        // Fetching the same file with a query string can still hit Tomcat's cache.
        const changes = JSON.parse(data);
        for (const sheet of document.styleSheets) {
            if (!sheet.href) continue;
            const url = new URL(sheet.href);
            if (url.origin !== location.origin) continue;
            // JSTL can append a session ID before Chrome has a session cookie.
            const css = changes[decodeURIComponent(url.pathname.replace(/;jsessionid=[^/]*$/i, ''))];
            if (css === undefined) continue;
            const parsed = new CSSStyleSheet();
            parsed.replaceSync(css);
            while (sheet.cssRules.length) sheet.deleteRule(sheet.cssRules.length - 1);
            for (const rule of parsed.cssRules) sheet.insertRule(rule.cssText, sheet.cssRules.length);
        }
    };
    window.addEventListener('pagehide', () => stream.close(), { once: true });
    window.addEventListener('pageshow', e => { if (e.persisted) connect(endpoint); }, { once: true });
}

// Only modify the generated copy. Restrict the client to a local GET request.
const snippet = `<% if ("GET".equals(request.getMethod()) &&
    ("127.0.0.1".equals(request.getRemoteAddr()) || "0:0:0:0:0:0:0:1".equals(request.getRemoteAddr()) || "::1".equals(request.getRemoteAddr()))) { %>
<script>if (${JSON.stringify([...origins])}.includes(location.origin)) {
    const startFixgoReload = () => (${connect})('http://127.0.0.1:${port}/fixgo');
    window.addEventListener('DOMContentLoaded', startFixgoReload, {once:true});
}</script>
<% } %>`;
const server = createServer((req, res) => {
    if (req.url !== '/fixgo' || req.method !== 'GET' || !origins.has(req.headers.origin)) {
        return res.writeHead(403).end();
    }
    res.writeHead(200, {
        'Content-Type': 'text/event-stream',
        'Access-Control-Allow-Origin': req.headers.origin,
        'Cache-Control': 'no-store',
    });
    res.write('retry: 1000\n\n');
    clients.add(res);
    res.on('close', () => clients.delete(res));
});

let timer, reloadTimer;
const previous = new Map();
function broadcast(data) {
    console.log(new Date().toISOString(), data === 'reload' ? 'Reload' : 'CSS', '->', clients.size, 'frames');
    for (const client of clients) client.write('data: ' + data + '\n\n');
}

function schedule() {
    clearTimeout(timer);
    timer = setTimeout(sync, 160);
}

function sync() {
    try {
        if (!existsSync(join(output, 'WEB-INF/web.xml'))) return;
        const styles = {};
        let reload = false;
        for (const entry of readdirSync(source, { recursive: true, withFileTypes: true })) {
            if (!entry.isFile() || !/\.(jspf?|html?|css|m?js|svg|png|jpe?g|gif|webp|avif|ico|woff2?)$/i.test(entry.name)) continue;
            const path = join(entry.parentPath, entry.name);
            const name = relative(source, path);
            const dest = join(output, name);
            let data = readFileSync(path);
            if (name.endsWith('.jsp')) {
                data = Buffer.from(data.toString().replace(/<\/head>/i, () => snippet + '\n</head>'));
            }
            const changed = previous.has(name) && !previous.get(name).equals(data);
            const copied = !existsSync(dest) || !data.equals(readFileSync(dest));
            if (copied) {
                mkdirSync(dirname(dest), { recursive: true });
                writeFileSync(dest, data);
            }
            previous.set(name, data);
            if (!changed && !copied) continue;
            if (name.endsWith('.css') && !name.startsWith('WEB-INF')) {
                styles['/fixgo_war_exploded/' + name.replaceAll('\\', '/')] = data.toString();
            } else {
                reload = true;
            }
        }
        if (Object.keys(styles).length) broadcast(JSON.stringify(styles));
        if (reload) {
            // Allow both Jasper and the Tomcat resource cache to pick up rapid saves.
            clearTimeout(reloadTimer);
            reloadTimer = setTimeout(() => broadcast('reload'), 5200);
        }
    } catch (err) {
        console.error(err.message);
        setTimeout(schedule, 1000);
    }
}

// A quick IntelliJ rerun can overlap the previous process by a few milliseconds.
const managed = process.argv[2] === '--tomcat';
let retries = 8;
server.on('error', err => {
    if (err.code === 'EADDRINUSE' && managed && retries-- > 0) {
        setTimeout(() => server.listen(port, '127.0.0.1'), 250);
        return;
    }
    console.error('FixGo Live Reload:', err.message);
    process.exit(1);
});
server.once('listening', () => {
    console.log('FixGo Live Reload listening on 127.0.0.1:' + port);
    watch(source, { recursive: true }, schedule);
    // IntelliJ can replace the exploded artifact during a redeploy.
    const target = join(root, 'target');
    mkdirSync(target, { recursive: true });
    const watcher = watch(target, { recursive: true }, (_, name) => {
        if (!name || name.endsWith('.jsp') || name.endsWith('web.xml')) schedule();
    });
    watcher.on('error', err => {
        console.warn('Target watcher stopped:', err.message);
        watcher.close();
    });
    sync();
});

// Don't overwrite a newer IntelliJ build when stopping the watcher.
function stop() {
    for (const [name, data] of previous) {
        if (!name.endsWith('.jsp')) continue;
        const dest = join(output, name);
        if (existsSync(dest) && data.equals(readFileSync(dest))) {
            writeFileSync(dest, data.toString().replace(snippet + '\n', ''));
        }
    }
    process.exit(0);
}
process.on('SIGINT', stop);
process.on('SIGTERM', stop);

// IntelliJ keeps the launching cmd.exe alive for the entire "catalina.bat run".
// Its lifetime also covers startup failures and forced stops.
if (managed) {
    // An optional PID lets us attach to an already-running Tomcat.
    const parent = process.argv[3] ? Number(process.argv[3]) : process.ppid;
    if (!Number.isSafeInteger(parent) || parent <= 0) throw Error('Invalid Tomcat PID');
    setInterval(() => {
        try {
            process.kill(parent, 0); // Check existence without sending a signal.
        } catch (err) {
            if (err.code === 'ESRCH') stop();
        }
    }, 500).unref();
}
server.listen(port, '127.0.0.1');
