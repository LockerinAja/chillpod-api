ALTER TABLE "public"."bookings"
  DROP CONSTRAINT "bookings_mode_check";

ALTER TABLE "public"."bookings"
  DROP CONSTRAINT "bookings_no_overlap";

ALTER TABLE "public"."bookings"
  DROP CONSTRAINT "bookings_status_check";

ALTER TABLE "public"."boxes"
  DROP CONSTRAINT "boxes_admin_state_check";

ALTER TABLE "public"."command_log"
  DROP CONSTRAINT "command_log_state_check";

ALTER TABLE "public"."command_log"
  DROP CONSTRAINT "command_log_type_check";

ALTER TABLE "public"."pins"
  DROP CONSTRAINT "pins_type_check";

ALTER TABLE "public"."bookings"
  ALTER COLUMN "status" SET DEFAULT 'booked'::text;

ALTER TABLE "public"."boxes"
  ALTER COLUMN "admin_state" SET DEFAULT 'available'::text;

ALTER TABLE "public"."command_log"
  ALTER COLUMN "state" SET DEFAULT 'pending'::text;

ALTER TABLE "public"."bookings"
  ADD CONSTRAINT "bookings_mode_check" CHECK ((mode = ANY (ARRAY['normal'::text, 'cooling'::text])));

ALTER TABLE "public"."bookings"
  ADD CONSTRAINT "bookings_no_overlap" EXCLUDE USING gist (box_id WITH =, time_range WITH &&) WHERE ((status <> 'cancelled'::text));

ALTER TABLE "public"."bookings"
  ADD CONSTRAINT "bookings_status_check"
    CHECK ((status = ANY (ARRAY['booked'::text, 'in_use'::text, 'delivered'::text, 'picked_up'::text, 'overdue'::text, 'completed'::text, 'cancelled'::text])));

ALTER TABLE "public"."boxes"
  ADD CONSTRAINT "boxes_admin_state_check" CHECK ((admin_state = ANY (ARRAY['available'::text, 'deactivated'::text, 'maintenance'::text])));

ALTER TABLE "public"."command_log"
  ADD CONSTRAINT "command_log_state_check" CHECK ((state = ANY (ARRAY['pending'::text, 'success'::text, 'failed'::text])));

ALTER TABLE "public"."command_log"
  ADD CONSTRAINT "command_log_type_check" CHECK ((type = ANY (ARRAY['unlock'::text, 'deactivate'::text, 'activate'::text, 'maintenance'::text, 'cooler_off'::text, 'reset'::text])));

ALTER TABLE "public"."pins"
  ADD CONSTRAINT "pins_type_check" CHECK ((type = ANY (ARRAY['customer'::text, 'delivery'::text])));
