-- 운영 시간은 자정부터 지난 분으로 저장한다. Java의 LocalTime은 24:00을 표현하지 못하기 때문이다.
CREATE TABLE place (
    id                  VARCHAR(20)  PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    building            VARCHAR(50)  NOT NULL,
    floor               INTEGER      NOT NULL,
    capacity            INTEGER      NOT NULL,
    open_minute         INTEGER      NOT NULL,
    close_minute        INTEGER      NOT NULL,
    max_booking_minutes INTEGER,     -- 비어 있으면 그날 안에서 제한이 없다
    requires_approval   BOOLEAN      NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    note                VARCHAR(500),
    CONSTRAINT ck_place_operating_hours CHECK (0 <= open_minute AND open_minute < close_minute AND close_minute <= 1440),
    CONSTRAINT ck_place_capacity CHECK (capacity > 0),
    CONSTRAINT ck_place_max_booking_minutes CHECK (max_booking_minutes >= 30 AND max_booking_minutes % 30 = 0)
);

CREATE TABLE place_amenity (
    place_id VARCHAR(20) NOT NULL REFERENCES place (id),
    amenity  VARCHAR(30) NOT NULL,
    PRIMARY KEY (place_id, amenity)
);
