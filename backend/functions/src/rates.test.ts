import assert from "node:assert/strict";
import {test} from "node:test";
import {buildPayload, parseCurrencies, parseLatest} from "./rates.js";

test("parseLatest keeps valid rates and the timestamp", () => {
  const latest = parseLatest({
    timestamp: 1_700_000_000,
    base: "USD",
    rates: {USD: 1, EUR: 0.92, BAD: "x", ZERO: 0, NEG: -1, INF: Infinity},
  });
  assert.equal(latest.timestamp, 1_700_000_000);
  assert.deepEqual(latest.rates, {USD: 1, EUR: 0.92});
});

test("parseLatest rejects responses it can't use", () => {
  assert.throws(() => parseLatest({error: true, status: 401, message: "invalid_app_id"}));
  assert.throws(() => parseLatest({timestamp: 1, rates: {}}));
  assert.throws(() => parseLatest(null));
});

test("parseCurrencies keeps non-empty names", () => {
  assert.deepEqual(parseCurrencies({USD: "US Dollar", XXX: "", NUM: 5}), {USD: "US Dollar"});
  assert.throws(() => parseCurrencies({}));
  assert.throws(() => parseCurrencies([]));
});

test("buildPayload keeps latest.json's fields and adds the names", () => {
  const payload = JSON.parse(
    buildPayload({timestamp: 5, rates: {USD: 1, JPY: 156.123456}}, {USD: "US Dollar", JPY: "Japanese Yen"})
  );
  assert.deepEqual(payload, {
    timestamp: 5,
    base: "USD",
    rates: {USD: 1, JPY: 156.123456},
    currencies: {USD: "US Dollar", JPY: "Japanese Yen"},
  });
});
