import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import searchHandler from "../api/search.js";
import streamHandler from "../api/stream.js";
import audioHandler from "../api/audio.js";
import lyricsHandler from "../api/lyrics.js";
import callbackHandler from "../api/auth/callback.js";

const DEV_DIR = path.resolve("web/build/kotlin-webpack/js/developmentExecutable");
const SYNC_DIR = path.resolve("web/build/js/packages/Sangeet-web/kotlin");
const RES_DIR = path.resolve("web/src/jsMain/resources");
const DIST_DIR = path.resolve("web/build/dist/js/productionExecutable");

const MIME = {
  ".html": "text/html; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".mjs": "application/javascript; charset=utf-8",
  ".wasm": "application/wasm",
  ".css": "text/css; charset=utf-8",
  ".png": "image/png",
  ".webp": "image/webp",
  ".json": "application/json; charset=utf-8",
};

function wrapRes(res) {
  res.status = (code) => {
    res.statusCode = code;
    return res;
  };
  res.json = (obj) => {
    if (!res.getHeader("Content-Type")) res.setHeader("Content-Type", "application/json; charset=utf-8");
    res.end(JSON.stringify(obj));
    return res;
  };
  res.send = (body) => {
    res.end(body);
    return res;
  };
  return res;
}

const server = http.createServer(async (req, res) => {
  const urlObj = new URL(req.url, "http://localhost:3000");
  req.query = Object.fromEntries(urlObj.searchParams.entries());
  const wrapped = wrapRes(res);

  try {
    if (urlObj.pathname === "/api/search") return await searchHandler(req, wrapped);
    if (urlObj.pathname === "/api/stream") return await streamHandler(req, wrapped);
    if (urlObj.pathname === "/api/audio") return await audioHandler(req, wrapped);
    if (urlObj.pathname === "/api/lyrics") return await lyricsHandler(req, wrapped);
    if (urlObj.pathname === "/api/auth/callback") return await callbackHandler(req, wrapped);

    const rel = urlObj.pathname === "/" ? "index.html" : urlObj.pathname.replace(/^\/+/, "");
    const candidates = [
      path.join(DEV_DIR, rel),
      path.join(RES_DIR, rel),
      path.join(DIST_DIR, rel),
    ];
    for (const filePath of candidates) {
      if (fs.existsSync(filePath) && fs.statSync(filePath).isFile()) {
        const ext = path.extname(filePath).toLowerCase();
        res.setHeader("Content-Type", MIME[ext] || "application/octet-stream");
        res.setHeader("Cache-Control", "no-store");
        fs.createReadStream(filePath).pipe(res);
        return;
      }
    }
    // SPA fallback
    const idxPath = path.join(RES_DIR, "index.html");
    res.setHeader("Content-Type", "text/html; charset=utf-8");
    fs.createReadStream(idxPath).pipe(res);
  } catch (err) {
    res.statusCode = 500;
    res.end(err?.message || "Internal error");
  }
});

server.listen(3000, "127.0.0.1", () => {
  console.log("Sangeet local dev server listening on http://127.0.0.1:3000");
});
