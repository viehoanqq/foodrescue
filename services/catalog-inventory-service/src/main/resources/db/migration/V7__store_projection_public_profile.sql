ALTER TABLE store_status_projection
    ADD COLUMN store_name VARCHAR(200),
    ADD COLUMN description TEXT,
    ADD COLUMN phone VARCHAR(30),
    ADD COLUMN address TEXT,
    ADD COLUMN image_url TEXT,
    ADD COLUMN open_time TIME,
    ADD COLUMN close_time TIME,
    ADD COLUMN rating NUMERIC(3, 2) NOT NULL DEFAULT 0,
    ADD COLUMN review_count BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN profile_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE store_status_projection
    ADD CONSTRAINT chk_store_projection_rating
        CHECK (rating >= 0 AND rating <= 5),
    ADD CONSTRAINT chk_store_projection_review_count
        CHECK (review_count >= 0),
    ADD CONSTRAINT chk_store_projection_profile_version
        CHECK (profile_version >= 0),
    ADD CONSTRAINT chk_store_projection_latitude
        CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    ADD CONSTRAINT chk_store_projection_longitude
        CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180);
