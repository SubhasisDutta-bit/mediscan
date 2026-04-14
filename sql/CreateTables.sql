

CREATE TABLE user_account (
  user_id        VARCHAR(120) PRIMARY KEY,   -- email as login
  password_hash  TEXT NOT NULL,              -- bcrypt/argon2 hash
  role           VARCHAR(30),  -- e.g., USER, ADMIN
  is_active		 BOOLEAN NOT NULL,
  last_login_at  TIMESTAMP,
  created_at     TIMESTAMP NOT NULL,         -- set from app
  updated_at     TIMESTAMP NOT NULL          -- set from app
);



CREATE INDEX idx_user_account_userid_ci ON user_account (LOWER(user_id));



CREATE SEQUENCE address_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE address (
  address_id   BIGSERIAL PRIMARY KEY,
  street1      VARCHAR(200) NOT NULL,
  street2      VARCHAR(200),
  city         VARCHAR(100) NOT NULL,
  state        VARCHAR(100) NOT NULL,
  country      VARCHAR(100) NOT NULL DEFAULT 'India',
  pincode      VARCHAR(12)  NOT NULL,      -- keep as text for leading zeros
  created_at   TIMESTAMP NOT NULL,         -- set from app
  updated_at   TIMESTAMP NOT NULL          -- set from app
);

CREATE TABLE user_profile (
  user_id        VARCHAR(120) PRIMARY KEY REFERENCES user_account(user_id), -- PK & FK
  first_name     VARCHAR(60) NOT NULL,
  last_name      VARCHAR(60) NOT NULL,
  preferred_name VARCHAR(60),
  phone_number   VARCHAR(20),
  created_at     TIMESTAMP NOT NULL,
  updated_at     TIMESTAMP NOT NULL
);





CREATE TABLE IF NOT EXISTS user_member (
  id            BIGSERIAL PRIMARY KEY,
  user_id        VARCHAR(120) REFERENCES user_account(user_id),
  full_name     VARCHAR(200) NOT NULL,
  relationship  VARCHAR(60) NOT NULL,
  date_of_birth DATE,
  sex           VARCHAR(16),
  phone         VARCHAR(40),
  notes         TEXT,
  is_active     BOOLEAN NOT NULL DEFAULT TRUE,
  is_primary    BOOLEAN NOT NULL DEFAULT FALSE,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);


CREATE TABLE IF NOT EXISTS member_avatar (
  member_id     BIGINT PRIMARY KEY REFERENCES user_member(id) ON DELETE CASCADE,
  mime_type     TEXT NOT NULL,  
  avatar_bytes  BYTEA NOT NULL,  
  width_px      INT  NOT NULL,
  height_px     INT  NOT NULL,
  checksum_sha1 TEXT,   
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),  
  CONSTRAINT ck_member_avatar_size CHECK (octet_length(avatar_bytes) <= 1048576)
);


-- Health issues (e.g., Fever, Cough) logged for a member
CREATE TABLE IF NOT EXISTS health_issue (
  id           BIGSERIAL PRIMARY KEY,
  member_id    BIGINT NOT NULL REFERENCES user_member(id) ON DELETE CASCADE,
  name         VARCHAR(200) NOT NULL,
  description  TEXT,
  occurred_at  TIMESTAMPTZ NOT NULL,               -- when it occurred/was logged
  resolved_at  TIMESTAMPTZ,                        -- optional end
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ck_health_issue_name_not_blank CHECK (length(btrim(name)) > 0),
  CONSTRAINT ck_health_issue_times CHECK (resolved_at IS NULL OR resolved_at >= occurred_at)
);



CREATE TABLE IF NOT EXISTS medication (
  id            BIGSERIAL PRIMARY KEY,
  member_id     BIGINT NOT NULL REFERENCES user_member(id) ON DELETE CASCADE,
  name          VARCHAR(200) NOT NULL,             -- e.g., Paracetamol
  strength      VARCHAR(100),                      -- "500 mg"
  form          VARCHAR(50),                       -- "tablet", "syrup", ...
  route         VARCHAR(50),                       -- "oral", "IV", ...
  dose          VARCHAR(100),                      -- "1 tablet", "10 mL"
  instructions  TEXT,                              -- "with food", notes, etc.
  is_prn        BOOLEAN NOT NULL DEFAULT FALSE,    -- as needed
  start_date    DATE NOT NULL,
  end_date      DATE,
  health_issue_id BIGINT REFERENCES health_issue(id), -- optional association
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ck_med_name_not_blank CHECK (length(btrim(name)) > 0),
  CONSTRAINT ck_med_dates CHECK (end_date IS NULL OR end_date >= start_date)
);

CREATE TABLE IF NOT EXISTS medication_dose_time (
  id             BIGSERIAL PRIMARY KEY,
  medication_id  BIGINT NOT NULL REFERENCES medication(id) ON DELETE CASCADE,
  time_of_day    TIME   NOT NULL,                    -- e.g., 08:00:00
  created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_med_time UNIQUE (medication_id, time_of_day)
);


CREATE TABLE IF NOT EXISTS medication_intake_log (
  id            BIGSERIAL PRIMARY KEY,
  medication_id BIGINT NOT NULL REFERENCES medication(id) ON DELETE CASCADE,
  taken_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  amount        VARCHAR(100),           -- optional (e.g., "1 tablet")
  notes         TEXT
);
CREATE INDEX IF NOT EXISTS idx_intake_med_time ON medication_intake_log(medication_id, taken_at DESC);

-- BMI tracking table
CREATE TABLE IF NOT EXISTS bmi_record (
  id           BIGSERIAL PRIMARY KEY,
  member_id    BIGINT NOT NULL REFERENCES user_member(id) ON DELETE CASCADE,
  weight_kg    DECIMAL(5,2) NOT NULL,                    -- weight in kilograms
  height_cm    DECIMAL(5,2) NOT NULL,                    -- height in centimeters
  bmi          DECIMAL(4,1) NOT NULL,                    -- calculated BMI
  recorded_at  TIMESTAMPTZ NOT NULL DEFAULT now(),        -- when the measurement was taken
  notes        TEXT,                                       -- optional notes
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ck_bmi_weight_positive CHECK (weight_kg > 0),
  CONSTRAINT ck_bmi_height_positive CHECK (height_cm > 0),
  CONSTRAINT ck_bmi_value_reasonable CHECK (bmi >= 10 AND bmi <= 100)
);

CREATE INDEX IF NOT EXISTS idx_bmi_member_date ON bmi_record(member_id, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_bmi_recorded_at ON bmi_record(recorded_at DESC);