function isSub(ext) {
    return ext === "srt" || ext === "ass" || ext === "ssa";
}

function getSize(size) {
    if (size <= 0) return "";
    if (size > 1024 * 1024 * 1024 * 1024.0) {
        size /= 1024 * 1024 * 1024 * 1024.0;
        return size.toFixed(2) + "TB";
    }
    if (size > 1024 * 1024 * 1024.0) {
        size /= 1024 * 1024 * 1024.0;
        return size.toFixed(2) + "GB";
    }
    if (size > 1024 * 1024.0) {
        size /= 1024 * 1024.0;
        return size.toFixed(2) + "MB";
    }
    size /= 1024.0;
    return size.toFixed(2) + "KB";
}

function removeExt(text) {
    return text.indexOf(".") > -1 ? text.substring(0, text.lastIndexOf(".")) : text;
}

function isVideoFormat(url) {
    const rule = /http((?!http).){12,}?\.(m3u8|mp4|flv|avi|mkv|rm|wmv|mpg|m4a|mp3)\?.*|http((?!http).){12,}\.(m3u8|mp4|flv|avi|mkv|rm|wmv|mpg|m4a|mp3)|http((?!http).)*?video\/tos*/;
    if (url.indexOf("url=http") > -1 || url.indexOf(".js") > -1 || url.indexOf(".css") > -1 || url.indexOf(".html") > -1) {
        return false;
    }
    return rule.test(url);
}

function jsonParse(input, json) {
    const jsonPlayData = JSON.parse(json);
    let url = jsonPlayData.url;
    if (url.startsWith("//")) url = "https:" + url;
    if (!url.startsWith("http")) return null;
    if (url === input && !isVideoFormat(url)) return null;
    const headers = {};
    const ua = jsonPlayData["user-agent"] || "";
    if (ua.trim().length > 0) headers["User-Agent"] = " " + ua;
    const referer = jsonPlayData.referer || "";
    if (referer.trim().length > 0) headers["Referer"] = " " + referer;
    return { header: headers, url: url };
}

function debug(obj) {
    for (const key in obj) {
        if (typeof obj[key] === "object") {
            debug(obj[key]);
        } else {
            console.debug(key + "=" + obj[key]);
        }
    }
}

export { isSub, getSize, removeExt, isVideoFormat, jsonParse, debug };
