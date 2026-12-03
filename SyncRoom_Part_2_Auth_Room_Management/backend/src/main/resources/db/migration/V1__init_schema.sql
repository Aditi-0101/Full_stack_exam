CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    platform_role VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE rooms (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_code VARCHAR(16) NOT NULL,
    name VARCHAR(100) NOT NULL,
    host_id BIGINT NOT NULL,
    is_private BOOLEAN NOT NULL DEFAULT FALSE,
    max_members INT NOT NULL DEFAULT 25,
    allow_dj_playback BOOLEAN NOT NULL DEFAULT FALSE,
    allow_listener_add_queue BOOLEAN NOT NULL DEFAULT TRUE,
    skip_threshold_percent INT NOT NULL DEFAULT 50,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT uk_rooms_room_code UNIQUE (room_code),
    CONSTRAINT fk_rooms_host FOREIGN KEY (host_id) REFERENCES users (id)
);

CREATE INDEX idx_rooms_status ON rooms (status);
CREATE INDEX idx_rooms_host ON rooms (host_id);

CREATE TABLE members (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    joined_at DATETIME(3) NOT NULL,
    last_active_at DATETIME(3) NOT NULL,
    connection_status VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_members_room_user UNIQUE (room_id, user_id),
    CONSTRAINT fk_members_room FOREIGN KEY (room_id) REFERENCES rooms (id),
    CONSTRAINT fk_members_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_members_room_active ON members (room_id, active);
CREATE INDEX idx_members_user_active ON members (user_id, active);

CREATE TABLE room_invitations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NOT NULL,
    invite_token VARCHAR(64) NOT NULL,
    invited_by BIGINT NOT NULL,
    invited_user_id BIGINT NULL,
    status VARCHAR(20) NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_invitations_token UNIQUE (invite_token),
    CONSTRAINT fk_invitations_room FOREIGN KEY (room_id) REFERENCES rooms (id),
    CONSTRAINT fk_invitations_by FOREIGN KEY (invited_by) REFERENCES users (id),
    CONSTRAINT fk_invitations_target FOREIGN KEY (invited_user_id) REFERENCES users (id)
);

CREATE INDEX idx_invitations_target_status ON room_invitations (invited_user_id, status);

CREATE TABLE tracks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    artist VARCHAR(120) NOT NULL,
    album VARCHAR(120) NULL,
    duration BIGINT NOT NULL,
    artwork_url VARCHAR(500) NULL,
    audio_source_url VARCHAR(500) NOT NULL,
    source_type VARCHAR(30) NOT NULL,
    uploaded_by BIGINT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_tracks_uploader FOREIGN KEY (uploaded_by) REFERENCES users (id)
);

CREATE INDEX idx_tracks_source_type ON tracks (source_type);

CREATE TABLE queue_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NOT NULL,
    track_id BIGINT NOT NULL,
    added_by BIGINT NOT NULL,
    position INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    added_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_queue_room FOREIGN KEY (room_id) REFERENCES rooms (id),
    CONSTRAINT fk_queue_track FOREIGN KEY (track_id) REFERENCES tracks (id),
    CONSTRAINT fk_queue_added_by FOREIGN KEY (added_by) REFERENCES users (id)
);

CREATE INDEX idx_queue_room_status_pos ON queue_items (room_id, status, position);

CREATE TABLE playback_states (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NOT NULL,
    current_track_id BIGINT NULL,
    current_queue_item_id BIGINT NULL,
    status VARCHAR(20) NOT NULL,
    position_ms BIGINT NOT NULL DEFAULT 0,
    server_timestamp BIGINT NOT NULL,
    sequence_number BIGINT NOT NULL DEFAULT 0,
    voting_round BIGINT NOT NULL DEFAULT 1,
    updated_by BIGINT NULL,
    CONSTRAINT uk_playback_room UNIQUE (room_id),
    CONSTRAINT fk_playback_room FOREIGN KEY (room_id) REFERENCES rooms (id),
    CONSTRAINT fk_playback_track FOREIGN KEY (current_track_id) REFERENCES tracks (id),
    CONSTRAINT fk_playback_queue_item FOREIGN KEY (current_queue_item_id) REFERENCES queue_items (id),
    CONSTRAINT fk_playback_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

CREATE TABLE votes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NOT NULL,
    track_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    voting_round BIGINT NOT NULL,
    vote_type VARCHAR(20) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_votes_round_user UNIQUE (room_id, track_id, voting_round, user_id),
    CONSTRAINT fk_votes_room FOREIGN KEY (room_id) REFERENCES rooms (id),
    CONSTRAINT fk_votes_track FOREIGN KEY (track_id) REFERENCES tracks (id),
    CONSTRAINT fk_votes_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_votes_room_track_round ON votes (room_id, track_id, voting_round);
