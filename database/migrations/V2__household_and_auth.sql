-- V2: household members and sign-in accounts (DATABASE.md sections 3.1 and 3.2).
-- Requires PostgreSQL 18 or later for uuidv7(); the target is PostgreSQL 19 (ADR-019).
-- Children have no user_accounts row (ADR-008). A deferred trigger enforces that the member is an ADULT.

CREATE TABLE households (
  id          uuid PRIMARY KEY DEFAULT uuidv7(),
  name        text NOT NULL CHECK (length(name) BETWEEN 1 AND 100),
  time_zone   text NOT NULL,
  created_at  timestamptz NOT NULL DEFAULT now(),
  updated_at  timestamptz NOT NULL DEFAULT now(),
  version     integer NOT NULL DEFAULT 0
);

CREATE TABLE family_members (
  id              uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id    uuid NOT NULL REFERENCES households(id) ON DELETE RESTRICT,
  display_name    text NOT NULL CHECK (length(display_name) BETWEEN 1 AND 60),
  kind            text NOT NULL CHECK (kind IN ('ADULT', 'CHILD')),
  colour          text NOT NULL CHECK (colour ~ '^#[0-9A-Fa-f]{6}$'),
  active          boolean NOT NULL DEFAULT true,
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  version         integer NOT NULL DEFAULT 0
);
CREATE INDEX family_members_household_idx ON family_members (household_id);

CREATE TABLE user_accounts (
  id                uuid PRIMARY KEY DEFAULT uuidv7(),
  member_id         uuid NOT NULL UNIQUE REFERENCES family_members(id) ON DELETE RESTRICT,
  username          text NOT NULL CHECK (username ~ '^[a-z0-9._-]{3,40}$'),
  password_hash     text NOT NULL,
  is_admin          boolean NOT NULL DEFAULT false,
  enabled           boolean NOT NULL DEFAULT true,
  failed_logins     integer NOT NULL DEFAULT 0,
  locked_until      timestamptz,
  last_login_at     timestamptz,
  created_at        timestamptz NOT NULL DEFAULT now(),
  updated_at        timestamptz NOT NULL DEFAULT now(),
  version           integer NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX user_accounts_username_idx ON user_accounts (lower(username));

CREATE TABLE sessions (
  id           uuid PRIMARY KEY DEFAULT uuidv7(),
  account_id   uuid NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
  token_hash   bytea NOT NULL UNIQUE,
  created_at   timestamptz NOT NULL DEFAULT now(),
  last_seen_at timestamptz NOT NULL DEFAULT now(),
  expires_at   timestamptz NOT NULL,
  revoked_at   timestamptz,
  user_agent   text,
  device_id    uuid,
  adult_rights_until timestamptz,
  CHECK ((device_id IS NULL) = (adult_rights_until IS NULL))
);
CREATE INDEX sessions_account_idx ON sessions (account_id) WHERE revoked_at IS NULL;

CREATE OR REPLACE FUNCTION user_accounts_require_adult() RETURNS trigger AS $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM family_members WHERE id = NEW.member_id AND kind = 'ADULT') THEN
    RAISE EXCEPTION 'user_accounts.member_id must reference an ADULT family member';
  END IF;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE CONSTRAINT TRIGGER user_accounts_adult_only
  AFTER INSERT OR UPDATE OF member_id ON user_accounts
  DEFERRABLE INITIALLY DEFERRED
  FOR EACH ROW EXECUTE FUNCTION user_accounts_require_adult();
