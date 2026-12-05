import assert from "node:assert/strict";
import { test } from "node:test";
import { orderProblems } from "./dev-data-order.mjs";

const itServices = {
  name: "R__dev_services.sql",
  sql: "INSERT INTO services (key) VALUES (1);",
};

test("finds dev data that uses a table another file fills only afterwards", () => {
  assert.deepEqual(
    orderProblems([
      itServices,
      {
        name: "R__dev_reply_templates.sql",
        sql: "INSERT INTO reply_templates SELECT p.id FROM services p;",
      },
      {
        name: "R__dev_request_type_groups.sql",
        sql: "UPDATE request_types SET group_name = 1;",
      },
      {
        name: "R__dev_services_types.sql",
        sql: "INSERT INTO request_types (id) VALUES (1);",
      },
    ]),
    [
      "R__dev_reply_templates.sql uses services, which R__dev_services.sql fills only afterwards: rename R__dev_reply_templates.sql so that it runs after R__dev_services.sql",
      "R__dev_request_type_groups.sql uses request_types, which R__dev_services_types.sql fills only afterwards: rename R__dev_request_type_groups.sql so that it runs after R__dev_services_types.sql",
    ],
  );
});

test("accepts dev data that runs after the files it depends on, in whatever order it is listed", () => {
  assert.deepEqual(
    orderProblems([
      {
        name: "R__dev_services_reply_templates.sql",
        sql: "INSERT INTO reply_templates SELECT p.id FROM services p JOIN reply_templates t ON true;",
      },
      itServices,
    ]),
    [],
  );
});
