CREATE TABLE "public"."credentials"
(
    "id"         uuid                     NOT NULL DEFAULT gen_random_uuid(),
    "package_id" uuid                     NOT NULL,
    "pin_hash"   character varying(255)   NOT NULL,
    "expires_at" timestamp with time zone NOT NULL,
    "is_active"  boolean                  NOT NULL DEFAULT TRUE,
    CONSTRAINT "credentials_pkey" PRIMARY KEY (id),
    CONSTRAINT "uq_credentials_pin_hash" UNIQUE (pin_hash)
);

ALTER TABLE "public"."credentials"
    ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."devices"
(
    "id"           uuid                     NOT NULL DEFAULT gen_random_uuid(),
    "device_name"  character varying(100)   NOT NULL,
    "device_type"  character varying(50)    NOT NULL,
    "token_hash"   character varying(255),
    "is_active"    boolean                  NOT NULL DEFAULT TRUE,
    "last_seen_at" timestamp with time zone,
    "created_at"   timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT "devices_pkey" PRIMARY KEY (id),
    CONSTRAINT "devices_token_hash_key" UNIQUE (token_hash)
);

ALTER TABLE "public"."devices"
    ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."locker_compartments"
(
    "id"                 uuid                     NOT NULL DEFAULT gen_random_uuid(),
    "compartment_number" integer                  NOT NULL,
    "device_id"          uuid                     NOT NULL,
    "status"             character varying(20)    NOT NULL DEFAULT 'AVAILABLE'::CHARACTER VARYING,
    "door_status"        character varying(20)    NOT NULL DEFAULT 'CLOSED'::CHARACTER VARYING,
    "temperature_c"      real,
    "humidity"           real,
    "package_detected"   boolean                  NOT NULL DEFAULT FALSE,
    "updated_at"         timestamp with time zone NOT NULL DEFAULT now(),
    "created_at"         timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT "chk_compartment_status"
        CHECK
            (((status)::text = ANY (ARRAY[('AVAILABLE':: CHARACTER VARYING)::text, ('OCCUPIED':: CHARACTER VARYING)::text, ('RESERVED':: CHARACTER VARYING)::text, ('MAINTENANCE':: CHARACTER
            VARYING)::text])
) ),
  CONSTRAINT "chk_door_status"
    CHECK
    (((door_status)::text = ANY (ARRAY[('OPEN'::CHARACTER VARYING)::text, ('CLOSED'::CHARACTER VARYING)::text, ('LOCKED'::CHARACTER VARYING)::text, ('UNLOCKED'::CHARACTER
    VARYING)::text]))),
  CONSTRAINT "chk_humidity" CHECK (((humidity IS NULL) OR ((humidity >= (0)::DOUBLE PRECISION) AND (humidity <= (100)::DOUBLE PRECISION)))),
  CONSTRAINT "locker_compartments_pkey" PRIMARY KEY (id)
);

ALTER TABLE "public"."locker_compartments"
    ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."packages"
(
    "id"             uuid                     NOT NULL DEFAULT gen_random_uuid(),
    "user_id"        uuid                     NOT NULL,
    "compartment_id" uuid                     NOT NULL,
    "status"         character varying(20)    NOT NULL DEFAULT 'PENDING'::CHARACTER VARYING,
    "booked_at"      timestamp with time zone NOT NULL DEFAULT now(),
    "pickedup_at"    timestamp with time zone,
    CONSTRAINT "chk_package_pickup_time" CHECK (((pickedup_at IS NULL) OR (pickedup_at >= booked_at))),
    CONSTRAINT "chk_package_status"
        CHECK
            (((status)::text = ANY (ARRAY[('PENDING':: CHARACTER VARYING)::text, ('STORED':: CHARACTER VARYING)::text, ('PICKED_UP':: CHARACTER VARYING)::text, ('CANCELLED':: CHARACTER
            VARYING)::text, ('EXPIRED':: CHARACTER VARYING)::text])
) ),
  CONSTRAINT "packages_pkey" PRIMARY KEY (id)
);

ALTER TABLE "public"."packages"
    ENABLE ROW LEVEL SECURITY;

CREATE TABLE "public"."users"
(
    "id"            uuid                     NOT NULL DEFAULT gen_random_uuid(),
    "name"          character varying(100)   NOT NULL,
    "email"         character varying(255)   NOT NULL,
    "hash_password" character varying(255)   NOT NULL,
    "phone"         character varying(20),
    "is_validated"  boolean                  NOT NULL DEFAULT FALSE,
    "created_at"    timestamp with time zone NOT NULL DEFAULT now(),
    "role"          character varying(20)    NOT NULL DEFAULT 'USER'::CHARACTER VARYING,
    CONSTRAINT "chk_users_role" CHECK (((role)::text = ANY (ARRAY[('USER':: CHARACTER VARYING)::text, ('ADMIN':: CHARACTER VARYING)::text])
) ),
  CONSTRAINT "users_email_key" UNIQUE (email),
  CONSTRAINT "users_pkey" PRIMARY KEY (id)
);

ALTER TABLE "public"."users"
    ENABLE ROW LEVEL SECURITY;

ALTER TABLE "public"."locker_compartments"
    ADD CONSTRAINT "fk_compartments_device" FOREIGN KEY (device_id) REFERENCES public.devices (id) ON DELETE RESTRICT;

ALTER TABLE "public"."packages"
    ADD CONSTRAINT "fk_packages_compartment" FOREIGN KEY (compartment_id) REFERENCES public.locker_compartments (id) ON DELETE RESTRICT;

ALTER TABLE "public"."credentials"
    ADD CONSTRAINT "fk_credentials_package" FOREIGN KEY (package_id) REFERENCES public.packages (id) ON DELETE CASCADE;

ALTER TABLE "public"."packages"
    ADD CONSTRAINT "fk_packages_user" FOREIGN KEY (user_id) REFERENCES public.users (id) ON DELETE RESTRICT;

CREATE INDEX idx_compartments_device_id ON public.locker_compartments USING btree (device_id);

CREATE INDEX idx_credentials_active_expiry ON public.credentials USING btree (is_active, expires_at);

CREATE INDEX idx_credentials_package_id ON public.credentials USING btree (package_id);

CREATE INDEX idx_packages_compartment_id ON public.packages USING btree (compartment_id);

CREATE INDEX idx_packages_status ON public.packages USING btree (status);

CREATE INDEX idx_packages_user_id ON public.packages USING btree (user_id);

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."credentials" TO "anon", "authenticated";

REVOKE all ON TABLE "public"."credentials" FROM "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."credentials" TO "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."credentials" TO "service_role";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."devices" TO "anon", "authenticated";

REVOKE all ON TABLE "public"."devices" FROM "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."devices" TO "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."devices" TO "service_role";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."locker_compartments" TO "anon", "authenticated";

REVOKE all ON TABLE "public"."locker_compartments" FROM "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."locker_compartments" TO "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."locker_compartments" TO "service_role";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."packages" TO "anon", "authenticated";

REVOKE all ON TABLE "public"."packages" FROM "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."packages" TO "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."packages" TO "service_role";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."users" TO "anon", "authenticated";

REVOKE all ON TABLE "public"."users" FROM "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."users" TO "postgres";

GRANT
DELETE
, INSERT, MAINTAIN, REFERENCES,
SELECT, TRIGGER, TRUNCATE,
UPDATE
ON TABLE "public"."users" TO "service_role";
