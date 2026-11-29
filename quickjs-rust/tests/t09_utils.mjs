import { isSub, getSize, removeExt, isVideoFormat, jsonParse } from '../../app/src/main/assets/js/lib/utils.js';

const results = [
    isSub('srt') === true,
    isSub('mp4') === false,
    getSize(1536) === '1.50KB',
    removeExt('movie.mp4') === 'movie',
    isVideoFormat('https://example.com/video.mp4') === true,
    isVideoFormat('https://example.com/app.js') === false,
    jsonParse('https://example.com/a.mp4', '{"url":"https://example.com/a.mp4","referer":"https://example.com"}').header.Referer === ' https://example.com'
];
if (results.some(value => !value)) throw new Error('utils regression failed: ' + JSON.stringify(results));
console.log('done utils');
