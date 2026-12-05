ALTER TABLE "public"."command_log"
  DROP CONSTRAINT "command_log_type_check";

ALTER TABLE "public"."command_log"
  ADD CONSTRAINT "command_log_type_check"
    CHECK
    ((type = ANY (ARRAY['unlock'::text, 'deactivate'::text, 'activate'::text, 'maintenance_on'::text, 'maintenance_off'::text, 'cooler_off'::text, 'cooler_on'::text,
    'reset'::text])));
