import assert from "node:assert/strict";
import test from "node:test";
import {
  blank,
  details,
  display,
  encode,
  examples,
  previewText,
} from "../src/pushMessage.ts";

test("Korean editor labels preserve stored keys and custom field names", () => {
  for (const draft of Object.values(examples)) {
    for (const text of [draft.title, draft.body]) {
      assert.equal(encode(display(text)), text);
    }
  }
  assert.equal(display("{{nickname}}님"), "{{닉네임}}님");
  assert.equal(encode("{{입력:점검 시간}}"), "{{input:점검 시간}}");
});

test("a repeated custom field requires one value and preserves literal replacement text", () => {
  const draft = {
    ...examples.maintenance,
    title: "{{input:점검 시간}}",
    inputs: { "input:점검 시간": "오후 8시" },
  };
  assert.deepEqual(details(draft).required, ["input:점검 시간"]);
  assert.equal(
    previewText(draft.body, draft),
    "오후 8시에는 잠시 장소를 저장할 수 없어요.",
  );
  assert.equal(
    previewText(draft.body, blank),
    "[점검 시간]에는 잠시 장소를 저장할 수 없어요.",
  );
});

test("switching to all members rejects recap fields and malformed placeholders", () => {
  assert.equal(details(examples.recap).incompatible, false);
  assert.equal(
    details({ ...examples.recap, audience: "ALL" }).incompatible,
    true,
  );
  for (const title of [
    "{{nickname}",
    "{{bad}}",
    "{{input:}}",
    "{{constructor}}",
  ]) {
    assert.equal(details({ ...blank, title }).invalid, true);
  }
});
