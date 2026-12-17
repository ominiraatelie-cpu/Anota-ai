export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    if (url.pathname.startsWith("/api/")) {
      const destino = "https://backend" + url.pathname.slice(4) + url.search;
      return env.BACKEND.fetch(destino, { method: req.method, headers: req.headers,
        body: ["GET","HEAD"].includes(req.method) ? undefined : req.body });
    }
    const m = url.pathname.match(/^\/(?:pc\/)?([a-f0-9]{40})$/);
    if (req.method === "GET" && m) {
      const r = await env.BACKEND.fetch("https://backend/pc/" + m[1]);
      if (!r.ok) return new Response("nao encontrado", { status: 404 });
      const html = (await r.text()).split("https://backend").join(url.origin + "/api");
      return new Response(html, { headers: {
        "Content-Type": "text/html; charset=utf-8",
        "Cache-Control": "no-store",
        "X-Robots-Tag": "noindex, nofollow" } });
    }
    return new Response("nao encontrado", { status: 404 });
  }
};
