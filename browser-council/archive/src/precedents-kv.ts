/**
 * The precedents table behind the `PRECEDENTS` KV binding under workerd: a service speaking the
 * KV namespace protocol workerd's `kvNamespace` binding expects (`GET /<key>?urlencoded=true`
 * for `get`, `GET /?key_count_limit=&prefix=&cursor=` for `list`), over a fixed table. On
 * Cloudflare the binding is a real KV namespace holding the same keys; this file is the local
 * stand-in and is not part of the deployed bundle.
 */

const PRECEDENTS: Record<string, string> = {
  "precedent/pizza": "Keeping It Real 1 (2019): a topping is whatever the kitchen was willing to put there.",
  "precedent/email": "Keeping It Real 4 (2020): the meeting was, on reflection, an email.",
  "precedent/coffee": "Keeping It Real 7 (2021): coffee served in chambers is a matter of procedure.",
  "precedent/meeting": "Keeping It Real 4 (2020): the meeting was, on reflection, an email.",
  "precedent/nebraska": "Keeping It Real 9 (2022): the retreat goes where the corn is tall.",
  "precedent/robot": "Keeping It Real 11 (2023): a speech must say who, or what, wrote it.",
  "precedent/cat": "Keeping It Real 12 (2023): the chair recognised the cat.",
  "precedent/pun": "Keeping It Real 13 (2024): one pun per session, intended.",
  "precedent/weather": "Keeping It Real 14 (2024): fair weather is a point of order.",
  "precedent/friday": "Keeping It Real 14 (2024): fair weather is a point of order.",
  "precedent/font": "Keeping It Real 15 (2025): the clerks shall not sigh.",
  "precedent/snack": "Keeping It Real 16 (2025): the snack line is read into the record in full.",
  "precedent/general": "Keeping It Real 0 (2018): the committee keeps it real.",
};

export default {
  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    if (request.method !== "GET") {
      return new Response("read-only", { status: 405 });
    }
    if (url.pathname === "/") {
      const prefix = url.searchParams.get("prefix") ?? "";
      const limit = Number(url.searchParams.get("key_count_limit") ?? url.searchParams.get("limit") ?? 1000);
      const keys = Object.keys(PRECEDENTS).filter((k) => k.startsWith(prefix)).sort().slice(0, limit).map((name) => ({ name }));
      return Response.json({ keys, list_complete: true, cursor: "" });
    }
    const key = decodeURIComponent(url.pathname.slice(1));
    const value = PRECEDENTS[key];
    if (value === undefined) {
      return new Response("not found", { status: 404 });
    }
    return new Response(value, { status: 200, headers: { "content-type": "text/plain" } });
  },
};
