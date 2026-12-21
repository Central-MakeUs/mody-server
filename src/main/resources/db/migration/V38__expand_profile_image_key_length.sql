ALTER TABLE member
    MODIFY COLUMN profile_image_key VARCHAR(2048) NULL;

ALTER TABLE group_member
    MODIFY COLUMN display_profile_image_key VARCHAR(2048) NULL;
