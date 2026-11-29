// Simulates a TVBox-style spider script workload (like the app runs via QuickJS)
const $$ = (() => {
    const cache = {};
    return (html, rule) => {
        if (!cache[rule]) cache[rule] = new RegExp(rule);
        return cache[rule].exec(html);
    };
})();

const SITE = {
    分类: "电影$1#剧集$2#综艺$3",
    url: "https://example.com/api/vod?page=fypage",
    headers: { "User-Agent": "okhttp/4.9.1", Referer: "https://example.com/" },
};

async function home() {
    const classes = SITE.分类.split("#").map((c) => {
        const [name, id] = c.split("$");
        return { type_name: name, type_id: parseInt(id) };
    });
    return { class: classes };
}

async function detail(ids) {
    const resp = await fetchJson(SITE.url.replace("fypage", ids));
    const html = resp.content;
    const m = $$(html, "<title>(.*?)</title>");
    const episodes = [];
    const re = /<a href="([^"]+)"[^>]*>([^<]+)<\/a>/g;
    let mm;
    while ((mm = re.exec(html)) !== null) {
        episodes.push({ name: mm[2], url: "https://example.com" + mm[1] });
    }
    return { title: m ? m[1] : "unknown", episodes };
}

// mock network
const responses = {
    "https://example.com/api/vod?page=7": {
        content: "<title>流浪地球</title><a href=\"/p/1\" class=\"play\">第1集</a><a href=\"/p/2\">第2集</a>",
    },
};
function fetchJson(url) {
    return new Promise((resolve, reject) => {
        setTimeout(() => {
            const r = responses[url];
            if (r) resolve(r);
            else reject(new Error("404: " + url));
        }, 5);
    });
}

(async () => {
    const homeData = await home();
    console.log("classes:", homeData.class.map((c) => c.type_name + ":" + c.type_id));
    const d = await detail(7);
    console.log("title:", d.title);
    console.log("episodes:", d.episodes.map((e) => e.name + "@" + e.url));
    try {
        await detail(999);
    } catch (e) {
        console.log("err:", e.message.substring(0, 4));
    }
    // local storage-ish object ops
    const store = {};
    const local = { get: (k, dv) => store[k] ?? dv, set: (k, v) => (store[k] = v) };
    local.set("token", "abc123");
    console.log("token:", local.get("token", "none"), "missing:", local.get("nope", "default"));
    // crypto-ish string ops (base64 by hand)
    const b64 = (s) => Buffer_from(s).toString("base64");
    function Buffer_from(s) { return { toString: (enc) => enc === "base64" ? btoa(s) : s }; }
    function btoa(s) {
        const chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        let out = "";
        for (let i = 0; i < s.length; i += 3) {
            const b = [s.charCodeAt(i), s.charCodeAt(i + 1), s.charCodeAt(i + 2)];
            out += chars[b[0] >> 2] + chars[((b[0] & 3) << 4) | ((b[1] || 0) >> 4)];
            out += b[1] === undefined ? "=" : chars[((b[1] & 15) << 2) | ((b[2] || 0) >> 6)];
            out += b[2] === undefined ? "=" : chars[b[2] & 63];
        }
        return out;
    }
    console.log("b64:", btoa("hello spider"));
    console.log("ua:", SITE.headers["User-Agent"]);
    globalThis._http = (url, options) => options.async === false ? "sync-response" : Promise.resolve("async-response");
    eval(__readFile("../app/src/main/assets/js/lib/net.js"));
    if (globalThis.req("https://example.com", {}) !== "sync-response") {
        throw new Error("spider req must default to synchronous HTTP");
    }
    console.log("req: sync");
    console.log("done spider");
})();
