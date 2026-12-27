import assert from "node:assert/strict";
import {test} from "node:test";
import {createTtlCache} from "./cache.js";

/** A load function that counts its calls and returns the next queued value. */
function counter<T>(...values: (T | undefined)[]) {
  const loader = {
    calls: 0,
    load: async () => values[loader.calls++],
  };
  return loader;
}

test("reuses the value until it expires", async () => {
  let time = 0;
  const loader = counter("a", "b");
  const get = createTtlCache(loader.load, 1000, () => time);

  assert.equal(await get(), "a");
  time = 999;
  assert.equal(await get(), "a");
  assert.equal(loader.calls, 1);

  time = 1000;
  assert.equal(await get(), "b");
  assert.equal(loader.calls, 2);
});

test("doesn't cache a missing value", async () => {
  const loader = counter(undefined, "a");
  const get = createTtlCache(loader.load, 1000, () => 0);

  assert.equal(await get(), undefined);
  assert.equal(await get(), "a");
  assert.equal(loader.calls, 2);
});

test("concurrent calls share one load", async () => {
  const loader = counter("a");
  const get = createTtlCache(loader.load, 1000, () => 0);

  const results = await Promise.all([get(), get(), get()]);
  assert.deepEqual(results, ["a", "a", "a"]);
  assert.equal(loader.calls, 1);
});

test("a failed load is retried on the next call", async () => {
  let calls = 0;
  const get = createTtlCache(async () => {
    if (calls++ === 0) throw new Error("boom");
    return "a";
  }, 1000, () => 0);

  await assert.rejects(get());
  assert.equal(await get(), "a");
});
