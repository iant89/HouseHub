-- V3: wall display and browser devices, pairing codes (DATABASE.md section 3.x, devices module).
-- Token and code values are stored only as SHA-256 hashes.

CREATE TABLE devices (
  id            uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id  uuid NOT NULL REFERENCES households(id) ON DELETE RESTRICT,
  name          text NOT NULL CHECK (length(name) BETWEEN 1 AND 60),
  kind          text NOT NULL CHECK (kind IN ('DISPLAY', 'BROWSER', 'ADMIN_CONSOLE')),
  token_hash    bytea NOT NULL UNIQUE,
  config        jsonb NOT NULL DEFAULT '{}',
  last_seen_at  timestamptz,
  revoked_at    timestamptz,
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now(),
  version       integer NOT NULL DEFAULT 0
);
CREATE INDEX devices_household_idx ON devices (household_id);

CREATE TABLE device_pairing_codes (
  id                    uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id          uuid NOT NULL REFERENCES households(id) ON DELETE CASCADE,
  code_hash             bytea NOT NULL UNIQUE,
  device_name           text NOT NULL CHECK (length(device_name) BETWEEN 1 AND 60),
  device_kind           text NOT NULL CHECK (device_kind IN ('DISPLAY', 'BROWSER', 'ADMIN_CONSOLE')),
  created_by_account_id uuid NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
  created_at            timestamptz NOT NULL DEFAULT now(),
  expires_at            timestamptz NOT NULL,
  used_at               timestamptz,
  device_id             uuid REFERENCES devices(id) ON DELETE CASCADE
);
CREATE INDEX device_pairing_codes_household_idx ON device_pairing_codes (household_id);
CREATE INDEX device_pairing_codes_account_idx ON device_pairing_codes (created_by_account_id);
CREATE INDEX device_pairing_codes_device_idx ON device_pairing_codes (device_id);
