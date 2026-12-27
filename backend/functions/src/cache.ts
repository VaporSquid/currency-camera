/**
 * Keeps the last value [load] returned for [ttlMs], so repeated calls within that time don't
 * load again. Calls made while a load is running share it instead of starting their own.
 * An `undefined` result isn't cached, so a missing value is retried on the next call.
 *
 * @param now The clock, replaceable in tests.
 */
export function createTtlCache<T>(
  load: () => Promise<T | undefined>,
  ttlMs: number,
  now: () => number = Date.now,
): () => Promise<T | undefined> {
  let cached: {value: T; expiresAt: number} | undefined;
  let pending: Promise<T | undefined> | undefined;

  return async () => {
    if (cached && now() < cached.expiresAt) return cached.value;
    if (!pending) {
      pending = load()
        .then((value) => {
          if (value !== undefined) cached = {value, expiresAt: now() + ttlMs};
          return value;
        })
        .finally(() => {
          pending = undefined;
        });
    }
    return pending;
  };
}
