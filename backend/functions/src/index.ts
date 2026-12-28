import {initializeApp} from "firebase-admin/app";
import {FieldValue, getFirestore} from "firebase-admin/firestore";
import {logger} from "firebase-functions";
import {onRequest} from "firebase-functions/v2/https";
import {defineSecret} from "firebase-functions/params";
import {onSchedule} from "firebase-functions/v2/scheduler";
import {createTtlCache} from "./cache.js";
import {buildPayload, CurrencyNames, parseCurrencies, parseLatest} from "./rates.js";

initializeApp();

/** The Open Exchange Rates App ID, kept in Secret Manager. */
const OER_APP_ID = defineSecret("OER_APP_ID");

const OER_BASE_URL = "https://openexchangerates.org/api";
const RATES_DOC = "rates/latest";
/** Currency names rarely change, so they're fetched once a day rather than every hour. */
const CURRENCY_NAMES_MAX_AGE_MS = 24 * 60 * 60 * 1000;
/** How long phones and the Hosting CDN may reuse a response. Rates only change hourly. */
const CACHE_SECONDS = 15 * 60;
/** How long a function instance reuses the payload it read from Firestore. */
const MEMORY_CACHE_MS = 5 * 60 * 1000;
const REQUEST_TIMEOUT_MS = 15_000;

/** What [refreshRates] stores and [rates] serves. */
interface StoredRates {
  /** The response body, stored ready to send. */
  payload: string;
  currencies: CurrencyNames;
  currenciesFetchedAt: number;
}

async function getJson(url: string): Promise<unknown> {
  const response = await fetch(url, {signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS)});
  // The URL isn't included in errors or logs: latest.json's contains the App ID.
  if (!response.ok) throw new Error(`Open Exchange Rates returned HTTP ${response.status}`);
  return response.json();
}

/**
 * Fetches the latest rates every hour and stores them with the currency names. If anything
 * fails, it throws before writing, so the last good rates keep being served.
 */
export const refreshRates = onSchedule(
  {schedule: "every 60 minutes", secrets: [OER_APP_ID], retryCount: 2, timeoutSeconds: 60},
  async () => {
    const ref = getFirestore().doc(RATES_DOC);
    const stored = (await ref.get()).data() as StoredRates | undefined;

    const latest = parseLatest(
      await getJson(`${OER_BASE_URL}/latest.json?app_id=${OER_APP_ID.value()}`)
    );

    let currencies = stored?.currencies;
    let currenciesFetchedAt = stored?.currenciesFetchedAt ?? 0;
    if (!currencies || Date.now() - currenciesFetchedAt > CURRENCY_NAMES_MAX_AGE_MS) {
      currencies = parseCurrencies(await getJson(`${OER_BASE_URL}/currencies.json`));
      currenciesFetchedAt = Date.now();
    }

    await ref.set({
      payload: buildPayload(latest, currencies),
      currencies,
      currenciesFetchedAt,
      updatedAt: FieldValue.serverTimestamp(),
    });
    logger.info("Stored rates", {
      rates: Object.keys(latest.rates).length,
      publishedAt: new Date(latest.timestamp * 1000).toISOString(),
    });
  }
);

/**
 * The stored payload, kept in the instance's memory for a few minutes so that requests reaching
 * the function (CDN misses) don't each read Firestore.
 */
const storedPayload = createTtlCache(async () => {
  const payload = (await getFirestore().doc(RATES_DOC).get()).get("payload");
  return typeof payload === "string" ? payload : undefined;
}, MEMORY_CACHE_MS);

/**
 * Serves the stored rates. Reached through Hosting at /v1/rates, whose CDN caches the response,
 * so most app requests never run this function.
 */
export const rates = onRequest({maxInstances: 10, memory: "256MiB"}, async (req, res) => {
  if (req.method !== "GET") {
    res.set("Allow", "GET").status(405).end();
    return;
  }
  // The CDN caches each query string separately, so random ones would skip the cache and run
  // this function every time. The app never sends one: send them to the plain URL the CDN
  // serves. The redirect is cached too, so repeating the same query doesn't run this again.
  if (req.originalUrl.includes("?")) {
    res.set("Cache-Control", `public, max-age=${CACHE_SECONDS}, s-maxage=${CACHE_SECONDS}`);
    res.redirect(301, req.path);
    return;
  }
  const payload = await storedPayload();
  if (typeof payload !== "string") {
    // Only before the first scheduled refresh has run.
    res.set("Cache-Control", "no-store").status(503).json({error: "Rates not available yet"});
    return;
  }
  res.set("Cache-Control", `public, max-age=${CACHE_SECONDS}, s-maxage=${CACHE_SECONDS}`);
  res.type("application/json").send(payload);
});
