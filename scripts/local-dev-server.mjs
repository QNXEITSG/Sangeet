import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import searchHandler from "../api/search.js";
import streamHandler from "../api/stream.js";
import audioHandler from "../api/audio.js";
import lyricsHandler from "../api/lyrics.js";
import callbackHandler from "../api/auth/callback.js";
import togetherConfigHandler from "../api/together/config.js";
import togetherCreateHandler from "../api/together/create.js";
import togetherJoinHandler from "../api/together/join.js";
import togetherStateHandler from "../api/together/state.js";
import togetherSyncHandler from "../api/together/sync.js";
import togetherLeaveHandler from "../api/together/leave.js";
import togetherEndHandler from "../api/together/end.js";
import togetherPermissionHandler from "../api/together/permission.js";

function loadEnvFile(filePath) {
  if (!fs.existsSync(filePath)) return;
  const content = fs.readFileSync(filePath, "utf8");
  for (const rawLine of content.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#")) continue;
    const eqIdx = line.indexOf("=");
    if (eqIdx <= 0) continue;
    const key = line.slice(0, eqIdx).trim();
    let val = line.slice(eqIdx + 1).trim();
    if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
      val = val.slice(1, -1);
    }
    if (!process.env[key]) {
      process.env[key] = val;
    }
  }
}

loadEnvFile(path.resolve(".env.local"));
loadEnvFile(path.resolve(".env"));

function readRequestBody(req) {
  return new Promise((resolve) => {
    if (req.method === "GET" || req.method === "HEAD" || req.method === "OPTIONS") {
      resolve(undefined);
      return;
    }
    const chunks = [];
    req.on("data", (c) => chunks.push(c));
    req.on("end", () => {
      const raw = Buffer.concat(chunks).toString("utf8");
      if (!raw.trim()) {
        resolve({});
        return;
      }
      try {
        resolve(JSON.parse(raw));
      } catch {
        resolve(raw);
      }
    });
    req.on("error", () => resolve({}));
  });
}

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
    if (urlObj.pathname.startsWith("/api/together/")) {
      req.body = await readRequestBody(req);
      if (urlObj.pathname === "/api/together/config") return await togetherConfigHandler(req, wrapped);
      if (urlObj.pathname === "/api/together/create") return await togetherCreateHandler(req, wrapped);
      if (urlObj.pathname === "/api/together/join") return await togetherJoinHandler(req, wrapped);
      if (urlObj.pathname === "/api/together/state") return await togetherStateHandler(req, wrapped);
      if (urlObj.pathname === "/api/together/sync") return await togetherSyncHandler(req, wrapped);
      if (urlObj.pathname === "/api/together/leave") return await togetherLeaveHandler(req, wrapped);
      if (urlObj.pathname === "/api/together/end") return await togetherEndHandler(req, wrapped);
      if (urlObj.pathname === "/api/together/permission") return await togetherPermissionHandler(req, wrapped);
    }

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
