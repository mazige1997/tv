// ============================================================
// 52sofa · TVBox 客户端薄壳 (type=3)
// 所有分类/搜索/详情/播放均由 https://all.myiptv.us.ci 统一处理，本文件不含解析逻辑。
// 由 Worker 动态生成，请勿手工修改。
// ============================================================
var BASE = 'https://all.myiptv.us.ci';
var KEY = '52sofa';
var UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36';

function callApi(path, params) {
  var qs = 'source=' + encodeURIComponent(KEY);
  if (params) {
    for (var k in params) {
      if (params[k] === undefined || params[k] === null) continue;
      qs += '&' + k + '=' + encodeURIComponent(params[k]);
    }
  }
  var r = null;
  try {
    r = req(BASE + path + '?' + qs, { headers: { 'User-Agent': UA }, method: 'get' });
  } catch (e) {
    return '';
  }
  var text = '';
  try {
    if (r == null) text = '';
    else if (typeof r === 'string') text = r;
    else if (r.content != null) text = String(r.content);
    else if (r.body != null) text = String(r.body);
  } catch (e2) { text = ''; }
  // 只接受 JSON：异常/网关错误页一律降级为空结果，避免引擎解析崩溃
  if (!text || text.charAt(0) !== '{') return '';
  return text;
}

function home() { return callApi('/api/home', null) || '{"class":[],"filters":{}}'; }
function homeVod() { return callApi('/api/homeVod', null) || '{"list":[]}'; }
function category(tid, pg, filter, extend) {
  var ext = {};
  try { ext = extend || {}; } catch (e) { ext = {}; }
  return callApi('/api/category', { tid: tid, pg: pg || 1, extend: JSON.stringify(ext) }) || '{"list":[],"page":1,"pagecount":1,"limit":0,"total":0}';
}
function detail(ids) { return callApi('/api/detail', { ids: ids }) || '{"list":[]}'; }
function search(wd, quick, pg) { return callApi('/api/search', { wd: wd, quick: quick || 0, pg: pg || 1 }) || '{"list":[]}'; }
function play(flag, id) {
  var out = callApi('/api/play', { flag: flag, id: id });
  return out || '{"parse":0,"url":""}';
}

function __jsEvalReturn() {
  return {
    title: '52sofa',
    host: BASE,
    url: BASE,
    timeout: 20,
    home: home,
    homeVod: homeVod,
    category: category,
    detail: detail,
    play: play,
    search: search,
    init: function () {}
  };
}
export { __jsEvalReturn };
