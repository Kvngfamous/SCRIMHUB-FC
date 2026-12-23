-- =====================================================================
-- eFootball matchmaking app: PostgreSQL schema (virtual coins, no cash)
-- =====================================================================
-- RULES BAKED INTO THIS DESIGN
--   1. Coins are free and virtual. There is NO purchase kind and NO
--      withdrawal kind in coin_kind. Never add one while real prizes exist.
--   2. The ledger is append-only. Balances change only through post_ledger().
--   3. Every match needs first-half AND second-half screenshots per submission.
--   4. Every settlement happens inside one transaction.
-- Requires PostgreSQL 13+ (gen_random_uuid is built in).
-- =====================================================================

BEGIN;

-- ---------- ENUMS ----------
CREATE TYPE coin_kind AS ENUM (
  'signup_bonus',      -- free, system
  'daily_login',       -- free, system
  'weekly_bonus',      -- free, system
  'daily_floor_topup', -- free, tops broke players up to the floor
  'sponsor_event',     -- free, admin
  'admin_gift',        -- free, admin (note is mandatory)
  'stake_lock',        -- coins reserved when a match is created (negative)
  'stake_refund',      -- draw or cancelled match (positive)
  'win_payout',        -- pool minus rake (positive)
  'tournament_entry',  -- negative
  'cosmetic_unlock',   -- negative
  'season_reset'       -- positive or negative, brings wallet back to start amount
);

CREATE TYPE match_status AS ENUM (
  'pending',               -- created, waiting for both players to accept
  'in_progress',           -- stakes locked, match being played
  'awaiting_confirmation', -- at least one side has submitted the result
  'disputed',              -- scores or screenshots disagree
  'settled',               -- coins paid out, ratings updated
  'cancelled'              -- never started, stakes refunded
);

CREATE TYPE screenshot_half AS ENUM ('first', 'second');
CREATE TYPE dispute_status  AS ENUM ('open', 'resolved');
CREATE TYPE dispute_outcome AS ENUM ('a_wins', 'b_wins', 'draw', 'void');

-- ---------- USERS ----------
CREATE TABLE users (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  phone_e164    text NOT NULL UNIQUE,              -- one account per phone number
  username      text NOT NULL UNIQUE CHECK (char_length(username) BETWEEN 3 AND 20),
  efootball_id  text,                              -- in-game ID shown on screenshots
  is_admin      boolean NOT NULL DEFAULT false,
  status        text NOT NULL DEFAULT 'active' CHECK (status IN ('active','suspended','banned')),
  created_at    timestamptz NOT NULL DEFAULT now()
);

-- ---------- SEASONS ----------
CREATE TABLE seasons (
  id            serial PRIMARY KEY,
  name          text NOT NULL,
  starts_at     timestamptz NOT NULL,
  ends_at       timestamptz NOT NULL CHECK (ends_at > starts_at),
  start_coins   bigint NOT NULL DEFAULT 1000 CHECK (start_coins >= 0)
);

-- ---------- RATINGS (Elo) ----------
CREATE TABLE ratings (
  user_id        uuid PRIMARY KEY REFERENCES users(id),
  rating         integer NOT NULL DEFAULT 1000,
  matches_played integer NOT NULL DEFAULT 0,
  last_match_at  timestamptz
);

-- ---------- WALLETS + LEDGER ----------
CREATE TABLE wallets (
  user_id     uuid PRIMARY KEY REFERENCES users(id),
  balance     bigint NOT NULL DEFAULT 0 CHECK (balance >= 0),  -- can never go negative
  updated_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE coin_ledger (
  id            bigserial PRIMARY KEY,
  user_id       uuid NOT NULL REFERENCES users(id),
  amount        bigint NOT NULL CHECK (amount <> 0),
  kind          coin_kind NOT NULL,
  balance_after bigint NOT NULL CHECK (balance_after >= 0),
  match_id      uuid,                              -- FK added after matches table
  created_by    uuid REFERENCES users(id),         -- the admin, for gifts and events
  note          text,
  created_at    timestamptz NOT NULL DEFAULT now(),
  -- sign of amount must match the kind
  CONSTRAINT ledger_sign CHECK (
    (kind IN ('stake_lock','tournament_entry','cosmetic_unlock') AND amount < 0)
    OR (kind IN ('signup_bonus','daily_login','weekly_bonus','daily_floor_topup',
                 'sponsor_event','admin_gift','stake_refund','win_payout') AND amount > 0)
    OR (kind = 'season_reset')
  ),
  -- admin gifts and sponsor events must say who gave them and why
  CONSTRAINT ledger_admin_audit CHECK (
    kind NOT IN ('admin_gift','sponsor_event')
    OR (created_by IS NOT NULL AND note IS NOT NULL AND char_length(note) >= 5)
  )
);

CREATE INDEX idx_ledger_user_time ON coin_ledger (user_id, created_at DESC);
CREATE INDEX idx_ledger_match     ON coin_ledger (match_id);

-- Append-only: block edits and deletes on the ledger
CREATE FUNCTION forbid_ledger_change() RETURNS trigger AS $$
BEGIN
  RAISE EXCEPTION 'coin_ledger is append-only';
END; $$ LANGUAGE plpgsql;

CREATE TRIGGER ledger_no_update_delete
  BEFORE UPDATE OR DELETE ON coin_ledger
  FOR EACH ROW EXECUTE FUNCTION forbid_ledger_change();

-- The ONLY way coins move
CREATE FUNCTION post_ledger(
  p_user   uuid,
  p_amount bigint,
  p_kind   coin_kind,
  p_match  uuid DEFAULT NULL,
  p_by     uuid DEFAULT NULL,
  p_note   text DEFAULT NULL
) RETURNS bigint AS $$
DECLARE
  new_balance bigint;
BEGIN
  UPDATE wallets
     SET balance = balance + p_amount, updated_at = now()
   WHERE user_id = p_user
   RETURNING balance INTO new_balance;      -- CHECK (balance >= 0) rejects overdrafts
  IF new_balance IS NULL THEN
    RAISE EXCEPTION 'wallet not found for user %', p_user;
  END IF;
  INSERT INTO coin_ledger (user_id, amount, kind, balance_after, match_id, created_by, note)
  VALUES (p_user, p_amount, p_kind, new_balance, p_match, p_by, p_note);
  RETURN new_balance;
END; $$ LANGUAGE plpgsql;

-- ---------- MATCHES ----------
CREATE TABLE matches (
  id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  season_id        integer REFERENCES seasons(id),
  player_a         uuid NOT NULL REFERENCES users(id),
  player_b         uuid NOT NULL REFERENCES users(id),
  stake            bigint NOT NULL CHECK (stake IN (100, 250, 500)),  -- fixed tiers
  rake_percent     integer NOT NULL DEFAULT 10 CHECK (rake_percent BETWEEN 0 AND 30),
  status           match_status NOT NULL DEFAULT 'pending',
  created_at       timestamptz NOT NULL DEFAULT now(),
  started_at       timestamptz,
  result_deadline  timestamptz,                    -- started_at + 90 min upload window
  score_a          smallint CHECK (score_a >= 0),
  score_b          smallint CHECK (score_b >= 0),
  winner_id        uuid REFERENCES users(id),       -- NULL = draw (once settled)
  rake_amount      bigint,
  rating_a_before  integer,
  rating_b_before  integer,
  rating_a_after   integer,
  rating_b_after   integer,
  settled_at       timestamptz,
  CONSTRAINT different_players CHECK (player_a <> player_b),
  CONSTRAINT winner_is_player  CHECK (winner_id IS NULL OR winner_id IN (player_a, player_b))
);

CREATE INDEX idx_matches_a    ON matches (player_a, created_at DESC);
CREATE INDEX idx_matches_b    ON matches (player_b, created_at DESC);
CREATE INDEX idx_matches_open ON matches (status) WHERE status NOT IN ('settled','cancelled');

ALTER TABLE coin_ledger
  ADD CONSTRAINT ledger_match_fk FOREIGN KEY (match_id) REFERENCES matches(id);

-- ---------- RESULT SUBMISSIONS ----------
CREATE TABLE match_submissions (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  match_id      uuid NOT NULL REFERENCES matches(id),
  submitted_by  uuid NOT NULL REFERENCES users(id),
  goals_for     smallint NOT NULL CHECK (goals_for BETWEEN 0 AND 30),
  goals_against smallint NOT NULL CHECK (goals_against BETWEEN 0 AND 30),
  submitted_at  timestamptz NOT NULL DEFAULT now(),
  UNIQUE (match_id, submitted_by)
);

CREATE TABLE match_screenshots (
  id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  submission_id      uuid NOT NULL REFERENCES match_submissions(id) ON DELETE CASCADE,
  half               screenshot_half NOT NULL,
  storage_key        text NOT NULL,
  sha256             char(64) NOT NULL UNIQUE,
  half_score_for     smallint,
  half_score_against smallint,
  uploaded_at        timestamptz NOT NULL DEFAULT now(),
  UNIQUE (submission_id, half)
);

CREATE VIEW complete_submissions AS
SELECT s.*
FROM match_submissions s
WHERE (SELECT count(DISTINCT half) FROM match_screenshots ms WHERE ms.submission_id = s.id) = 2;

-- ---------- DISPUTES ----------
CREATE TABLE disputes (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  match_id     uuid NOT NULL REFERENCES matches(id),
  opened_by    uuid REFERENCES users(id),
  reason       text NOT NULL,
  status       dispute_status NOT NULL DEFAULT 'open',
  outcome      dispute_outcome,
  resolved_by  uuid REFERENCES users(id),
  admin_note   text,
  opened_at    timestamptz NOT NULL DEFAULT now(),
  resolved_at  timestamptz,
  CONSTRAINT resolved_has_outcome CHECK (
    status = 'open' OR (outcome IS NOT NULL AND resolved_by IS NOT NULL AND resolved_at IS NOT NULL)
  )
);

CREATE UNIQUE INDEX one_open_dispute_per_match ON disputes (match_id) WHERE status = 'open';

-- ---------- RATING HISTORY + ABUSE FLAGS ----------
CREATE TABLE rating_events (
  id          bigserial PRIMARY KEY,
  user_id     uuid NOT NULL REFERENCES users(id),
  match_id    uuid NOT NULL REFERENCES matches(id),
  before      integer NOT NULL,
  after       integer NOT NULL,
  k_factor    integer NOT NULL,
  created_at  timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, match_id)
);

CREATE TABLE risk_flags (
  id          bigserial PRIMARY KEY,
  user_id     uuid REFERENCES users(id),
  match_id    uuid REFERENCES matches(id),
  flag        text NOT NULL,
  detail      jsonb,
  created_at  timestamptz NOT NULL DEFAULT now(),
  reviewed    boolean NOT NULL DEFAULT false
);

CREATE VIEW pair_counts_7d AS
SELECT LEAST(player_a, player_b)    AS user_1,
       GREATEST(player_a, player_b) AS user_2,
       count(*)                     AS matches_last_7d
FROM matches
WHERE created_at > now() - interval '7 days'
  AND status = 'settled'
GROUP BY 1, 2;

-- ---------- NEW-USER SETUP ----------
CREATE FUNCTION create_user_wallet() RETURNS trigger AS $$
BEGIN
  INSERT INTO wallets (user_id, balance) VALUES (NEW.id, 0);
  INSERT INTO ratings (user_id) VALUES (NEW.id);
  PERFORM post_ledger(NEW.id, 1000, 'signup_bonus', NULL, NULL, 'welcome bonus');
  RETURN NEW;
END; $$ LANGUAGE plpgsql;

CREATE TRIGGER trg_new_user AFTER INSERT ON users
  FOR EACH ROW EXECUTE FUNCTION create_user_wallet();

-- ---------- MATCH LIFECYCLE FUNCTIONS ----------
CREATE FUNCTION start_match(p_match uuid) RETURNS void AS $$
DECLARE m matches%ROWTYPE;
BEGIN
  SELECT * INTO m FROM matches WHERE id = p_match FOR UPDATE;
  IF m.status <> 'pending' THEN
    RAISE EXCEPTION 'match % is not pending', p_match;
  END IF;
  PERFORM post_ledger(m.player_a, -m.stake, 'stake_lock', m.id);
  PERFORM post_ledger(m.player_b, -m.stake, 'stake_lock', m.id);
  UPDATE matches
     SET status = 'in_progress',
         started_at = now(),
         result_deadline = now() + interval '90 minutes'
   WHERE id = p_match;
END; $$ LANGUAGE plpgsql;

CREATE FUNCTION settle_match(
  p_match   uuid,
  p_winner  uuid,
  p_score_a smallint,
  p_score_b smallint
) RETURNS void AS $$
DECLARE
  m      matches%ROWTYPE;
  pool   bigint;
  rake   bigint;
BEGIN
  SELECT * INTO m FROM matches WHERE id = p_match FOR UPDATE;
  IF m.status NOT IN ('awaiting_confirmation', 'disputed') THEN
    RAISE EXCEPTION 'match % cannot be settled from status %', p_match, m.status;
  END IF;
  IF p_winner IS NOT NULL AND p_winner NOT IN (m.player_a, m.player_b) THEN
    RAISE EXCEPTION 'winner must be one of the players';
  END IF;
  pool := m.stake * 2;
  IF p_winner IS NULL THEN
    PERFORM post_ledger(m.player_a, m.stake, 'stake_refund', m.id);
    PERFORM post_ledger(m.player_b, m.stake, 'stake_refund', m.id);
    rake := 0;
  ELSE
    rake := (pool * m.rake_percent) / 100;
    PERFORM post_ledger(p_winner, pool - rake, 'win_payout', m.id);
  END IF;
  UPDATE matches
     SET status = 'settled',
         score_a = p_score_a,
         score_b = p_score_b,
         winner_id = p_winner,
         rake_amount = rake,
         settled_at = now()
   WHERE id = p_match;
END; $$ LANGUAGE plpgsql;

CREATE FUNCTION cancel_match(p_match uuid) RETURNS void AS $$
DECLARE m matches%ROWTYPE;
BEGIN
  SELECT * INTO m FROM matches WHERE id = p_match FOR UPDATE;
  IF m.status = 'in_progress' THEN
    PERFORM post_ledger(m.player_a, m.stake, 'stake_refund', m.id);
    PERFORM post_ledger(m.player_b, m.stake, 'stake_refund', m.id);
  ELSIF m.status <> 'pending' THEN
    RAISE EXCEPTION 'match % cannot be cancelled from status %', p_match, m.status;
  END IF;
  UPDATE matches SET status = 'cancelled' WHERE id = p_match;
END; $$ LANGUAGE plpgsql;

CREATE FUNCTION admin_gift(p_admin uuid, p_user uuid, p_amount bigint, p_note text)
RETURNS bigint AS $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM users WHERE id = p_admin AND is_admin) THEN
    RAISE EXCEPTION 'only admins can gift coins';
  END IF;
  RETURN post_ledger(p_user, p_amount, 'admin_gift', NULL, p_admin, p_note);
END; $$ LANGUAGE plpgsql;

-- ---------- SANITY CHECK ----------
CREATE VIEW wallet_audit AS
SELECT w.user_id, w.balance AS wallet_balance, COALESCE(sum(l.amount), 0) AS ledger_sum
FROM wallets w
LEFT JOIN coin_ledger l ON l.user_id = w.user_id
GROUP BY w.user_id, w.balance
HAVING w.balance <> COALESCE(sum(l.amount), 0);

COMMIT;
