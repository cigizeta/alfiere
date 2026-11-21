// Placeholder proving that type stripping, node:test and tsc work end to end.
// Delete it once real tests exist.
import { test } from "node:test";
import assert from "node:assert/strict";

test("the toolchain runs TypeScript tests", () => {
  const sum: number = 1 + 1;
  assert.equal(sum, 2);
});
