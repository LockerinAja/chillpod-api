ALTER TABLE "public"."bookings"
  DROP CONSTRAINT "bookings_check";

ALTER TABLE "public"."bookings"
  ADD CONSTRAINT "bookings_check" CHECK ((end_time >= start_time));
