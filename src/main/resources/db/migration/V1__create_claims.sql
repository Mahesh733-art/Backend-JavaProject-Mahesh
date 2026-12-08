CREATE TABLE claims (
    id uuid PRIMARY KEY,
    claim_number varchar(40) NOT NULL UNIQUE,
    claimant_name varchar(120) NOT NULL,
    claimant_email varchar(254) NOT NULL,
    market varchar(2) NOT NULL CHECK (market IN ('AU', 'HK', 'MY', 'NZ', 'SG', 'TH')),
    claim_type varchar(20) NOT NULL CHECK (claim_type IN ('MOTOR', 'PROPERTY')),
    status varchar(30) NOT NULL CHECK (status IN (
        'SUBMITTED', 'IN_REVIEW', 'AWAITING_INFORMATION', 'APPROVED', 'REJECTED', 'SETTLED'
    )),
    incident_date date NOT NULL,
    incident_description varchar(2000) NOT NULL,
    assigned_officer varchar(120),
    currency varchar(3) NOT NULL,
    estimated_liability numeric(19, 4) NOT NULL CHECK (estimated_liability >= 0),
    settlement_amount numeric(19, 4) CHECK (settlement_amount >= 0),
    submitted_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    version bigint NOT NULL
);

CREATE INDEX idx_claims_status_submitted ON claims (status, submitted_at);
CREATE INDEX idx_claims_market_status ON claims (market, status);
CREATE INDEX idx_claims_officer_status ON claims (assigned_officer, status);

CREATE TABLE claim_activities (
    id uuid PRIMARY KEY,
    claim_id uuid NOT NULL REFERENCES claims (id),
    activity_type varchar(30) NOT NULL CHECK (activity_type IN (
        'SUBMITTED', 'ASSIGNED', 'REVIEW_STARTED', 'INFORMATION_REQUESTED',
        'INFORMATION_PROVIDED', 'APPROVED', 'REJECTED', 'SETTLED'
    )),
    actor varchar(120) NOT NULL,
    details varchar(2000) NOT NULL,
    created_at timestamp with time zone NOT NULL
);
CREATE INDEX idx_claim_activities_claim_created ON claim_activities (claim_id, created_at);

CREATE TABLE claim_event_outbox (
    id uuid PRIMARY KEY,
    claim_id uuid NOT NULL,
    payload text NOT NULL,
    created_at timestamp with time zone NOT NULL,
    published_at timestamp with time zone,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    last_error varchar(1000)
);
CREATE INDEX idx_claim_event_outbox_pending ON claim_event_outbox (published_at, created_at);
