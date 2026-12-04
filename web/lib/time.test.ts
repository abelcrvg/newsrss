import assert from "node:assert/strict";
import test from "node:test";
import { inferMissingDates } from "./time";

type TestItem = { id: string; publishedAt?: string };

test("undated stories are anchored below the newest dated story", () => {
  const items = [
    { id: "new", publishedAt: "2026-12-04T10:00:00.000Z" },
    { id: "undated" },
    { id: "old", publishedAt: "2026-12-04T08:00:00.000Z" }
  ];

  const result = inferMissingDates(items);

  assert.equal(result[1].publishedAt, "2026-12-04T09:59:00.000Z");
  const order = [...result]
    .sort((a, b) => Date.parse(b.publishedAt || "") - Date.parse(a.publishedAt || ""))
    .map(item => item.id);
  assert.deepEqual(order, ["new", "undated", "old"]);
});

test("a fully undated batch is anchored to now and keeps discovery order", () => {
  const now = Date.parse("2026-12-04T12:00:00.000Z");
  const result = inferMissingDates<TestItem>([{ id: "first" }, { id: "second" }], now);

  assert.equal(result[0].publishedAt, "2026-12-04T11:59:00.000Z");
  assert.equal(result[1].publishedAt, "2026-12-04T11:58:00.000Z");
});

test("complete batches are returned untouched", () => {
  const items = [{ id: "a", publishedAt: "2026-12-04T10:00:00.000Z" }];
  assert.equal(inferMissingDates(items), items);
});
