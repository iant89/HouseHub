-- Display PINs (ADR-017, ADR-026, DATABASE.md section 3.3). Each parent has their own 4-digit PIN, hashed with
-- Argon2id, with its own lockout. A display unlock records which parent unlocked it.

CREATE TABLE parent_pins (
  account_id      uuid PRIMARY KEY REFERENCES user_accounts(id) ON DELETE CASCADE,
  household_id    uuid NOT NULL REFERENCES households(id) ON DELETE CASCADE,
  pin_hash        text NOT NULL,
  failed_attempts integer NOT NULL DEFAULT 0,
  locked_until    timestamptz,
  updated_at      timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX parent_pins_household_idx ON parent_pins (household_id);

CREATE TABLE pin_unlocks (
  id         uuid PRIMARY KEY DEFAULT uuidv7(),
  device_id  uuid NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
  account_id uuid NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
  expires_at timestamptz NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX pin_unlocks_device_idx ON pin_unlocks (device_id, expires_at);
CREATE INDEX pin_unlocks_account_idx ON pin_unlocks (account_id);
