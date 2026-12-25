/** Currency ISO code -> rate against USD. */
export type Rates = Record<string, number>;

/** Currency ISO code -> display name. */
export type CurrencyNames = Record<string, string>;

export interface Latest {
  /** When Open Exchange Rates published the rates, in seconds since the epoch. */
  timestamp: number;
  rates: Rates;
}

function isObject(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

/** Reads a latest.json response, keeping only valid positive rates. Throws if none are usable. */
export function parseLatest(json: unknown): Latest {
  if (!isObject(json) || !isObject(json.rates) || typeof json.timestamp !== "number") {
    throw new Error("Unexpected latest.json response");
  }
  const rates: Rates = {};
  for (const [isoCode, rate] of Object.entries(json.rates)) {
    if (typeof rate === "number" && Number.isFinite(rate) && rate > 0) rates[isoCode] = rate;
  }
  if (Object.keys(rates).length === 0) throw new Error("latest.json contained no rates");
  return {timestamp: json.timestamp, rates};
}

/** Reads a currencies.json response, keeping only non-empty names. Throws if none are usable. */
export function parseCurrencies(json: unknown): CurrencyNames {
  if (!isObject(json)) throw new Error("Unexpected currencies.json response");
  const names: CurrencyNames = {};
  for (const [isoCode, name] of Object.entries(json)) {
    if (typeof name === "string" && name.length > 0) names[isoCode] = name;
  }
  if (Object.keys(names).length === 0) throw new Error("currencies.json contained no currencies");
  return names;
}

/**
 * The JSON the app downloads. It keeps latest.json's field names, so the app can read `rates`
 * the same way it does today, and adds the currency names under `currencies`.
 */
export function buildPayload(latest: Latest, currencies: CurrencyNames): string {
  return JSON.stringify({
    timestamp: latest.timestamp,
    base: "USD",
    rates: latest.rates,
    currencies,
  });
}
