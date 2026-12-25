-- Wall display PIN (ADR-017, DATABASE.md section 3.3). One PIN per household; unlocks are short-lived per display.

CREATE TABLE display_pin (
  household_id      uuid PRIMARY KEY REFERENCES households(id) ON DELETE CASCADE,
  pin_hash          text NOT NULL,
  failed_attempts   integer NOT NULL DEFAULT 0,
  locked_until      timestamptz,
  set_by_account_id uuid REFERENCES user_accounts(id) ON DELETE SET NULL,
  updated_at        timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX display_pin_set_by_idx ON display_pin (set_by_account_id);

CREATE TABLE pin_unlocks (
  id         uuid PRIMARY KEY DEFAULT uuidv7(),
  device_id  uuid NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
  expires_at timestamptz NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX pin_unlocks_device_idx ON pin_unlocks (device_id, expires_at);
