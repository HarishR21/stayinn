CREATE TABLE stay_review (
    booking_id uuid PRIMARY KEY REFERENCES booked_stay,
    hotel_id uuid NOT NULL REFERENCES hotel,
    first_name text NOT NULL,
    stay_month date NOT NULL CHECK (extract(day from stay_month) = 1),
    rating smallint NOT NULL CHECK (rating BETWEEN 1 AND 5),
    feedback text CHECK (char_length(feedback) <= 1000),
    published_at timestamptz NOT NULL
);

CREATE INDEX hotel_reviews ON stay_review(hotel_id, published_at DESC, booking_id) INCLUDE (rating);

CREATE VIEW hotel_rating AS
SELECT hotel_id, avg(rating) AS average, count(*) AS reviews
FROM stay_review GROUP BY hotel_id;
