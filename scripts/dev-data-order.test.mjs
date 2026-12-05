import assert from "node:assert/strict";
import { test } from "node:test";
import { orderProblems } from "./dev-data-order.mjs";

const supportDesks = {
  name: "R__dev_support_desks.sql",
  sql: "INSERT INTO support_desks (key) VALUES (1);",
};

test("finds dev data that uses a table another file fills only afterwards", () => {
  assert.deepEqual(
    orderProblems([
      supportDesks,
      {
        name: "R__dev_reply_templates.sql",
        sql: "INSERT INTO reply_templates SELECT p.id FROM support_desks p;",
      },
      {
        name: "R__dev_request_type_groups.sql",
        sql: "UPDATE request_types SET group_name = 1;",
      },
      {
        name: "R__dev_support_desks_types.sql",
        sql: "INSERT INTO request_types (id) VALUES (1);",
      },
    ]),
    [
      "R__dev_reply_templates.sql uses support_desks, which R__dev_support_desks.sql fills only afterwards: rename R__dev_reply_templates.sql so that it runs after R__dev_support_desks.sql",
      "R__dev_request_type_groups.sql uses request_types, which R__dev_support_desks_types.sql fills only afterwards: rename R__dev_request_type_groups.sql so that it runs after R__dev_support_desks_types.sql",
    ],
  );
});

test("accepts dev data that runs after the files it depends on, in whatever order it is listed", () => {
  assert.deepEqual(
    orderProblems([
      {
        name: "R__dev_support_desks_reply_templates.sql",
        sql: "INSERT INTO reply_templates SELECT p.id FROM support_desks p JOIN reply_templates t ON true;",
      },
      supportDesks,
    ]),
    [],
  );
});
