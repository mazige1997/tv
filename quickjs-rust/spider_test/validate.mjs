// Subscription validation harness — mirrors the app's JsSpider load chain:
// 1. import * as spider from <api>
// 2. const ret = spider.__jsEvalReturn()
// 3. ret.init(); ret.home(); ret.category(); ret.detail(); ret.search(); ret.play()
const CONF = JSON.parse(__readFile("subscribe_test.json"));
const nativeReq = globalThis.req;
globalThis.req = (url, options) => nativeReq(url, Object.assign({ async: false }, options));
console.log("sites:", CONF.sites.length);

const results = [];
for (const site of CONF.sites) {
    const entry = { key: site.key, ok: false, steps: [] };
    try {
        // dynamic-style load: fetch script text, run as module via helper
        const mod = await __loadModule(site.api);
        const ret = mod.__jsEvalReturn();
        entry.steps.push("export:ok");
        if (typeof ret.init === "function") ret.init();
        const homeJson = ret.home();
        const home = JSON.parse(homeJson);
        entry.steps.push("home:class=" + (home.class ? home.class.length : "?"));
        if (home.class && home.class.length > 0) {
            const tid = home.class[home.class.length > 1 ? 1 : 0].type_id;
            const catJson = ret.category(tid, 1, {}, {});
            const cat = JSON.parse(catJson);
            entry.steps.push("category:list=" + cat.list.length);
        }
        const sJson = ret.search("test", 0, 1);
        const s = JSON.parse(sJson);
        entry.steps.push("search:list=" + s.list.length);
        if (s.list && s.list.length > 0) {
            const d = JSON.parse(ret.detail(s.list[0].vod_id));
            entry.steps.push("detail:list=" + (d.list ? d.list.length : "?"));
            if (d.list && d.list.length > 0 && d.list[0].vod_play_url) {
                const firstFlag = (d.list[0].vod_play_from || "$$").split("$$$")[0];
                const firstEp = d.list[0].vod_play_url.split("$$$")[0].split("#")[0];
                const pUrl = firstEp.split("$").pop();
                const pJson = ret.play(firstFlag, pUrl);
                const play = JSON.parse(pJson);
                entry.steps.push("play:url=" + (play.url || "").substring(0, 30));
            }
        }
        entry.ok = home.class.length > 0;
        if (!entry.ok) entry.steps.push("home:empty");
    } catch (e) {
        entry.steps.push("ERROR: " + (e && e.message ? e.message : String(e)));
    }
    results.push(entry);
    console.log(entry.ok ? "PASS" : "FAIL", entry.key, "|", entry.steps.join(" | "));
}
const pass = results.filter(r => r.ok).length;
console.log("SUMMARY:", pass + "/" + results.length, "sites passed");
if (pass !== results.length) throw new Error("some sites failed");
