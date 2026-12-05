-- CREATE TABLES (Parent Tables First)

CREATE TABLE Customer (
    Customer_ID INT PRIMARY KEY,
    FName       VARCHAR(50) NOT NULL,
    LName       VARCHAR(50) NOT NULL,
    PhoneNumber VARCHAR(15) NOT NULL
);

CREATE TABLE Barber (
    Barber_ID   INT PRIMARY KEY,
    FName       VARCHAR(50) NOT NULL,
    LName       VARCHAR(50) NOT NULL,
    PhoneNumber VARCHAR(15) NOT NULL
);

CREATE TABLE Service (
    Service_ID    INT PRIMARY KEY,
    ServiceName   VARCHAR(50) NOT NULL,
    Duration_mins INT NOT NULL
);

CREATE TABLE Barber_Service (
    Barber_Service_ID INT PRIMARY KEY,
    Barber_ID         INT NOT NULL,
    Service_ID        INT NOT NULL,
    Price             DECIMAL(10, 2) NOT NULL,
    Commission_Rate   DECIMAL(5, 2) NOT NULL
);

CREATE TABLE Availability (
    Availability_ID INT PRIMARY KEY,
    Barber_ID       INT NOT NULL,
    StartTime       TIMESTAMP NOT NULL,
    EndTime         TIMESTAMP NOT NULL
);

CREATE TABLE Appointment (
    Appointment_ID    INT PRIMARY KEY,
    Customer_ID       INT NOT NULL,
    Barber_Service_ID INT NOT NULL,
    Availability_ID   INT NOT NULL,
    Status            VARCHAR(20) NOT NULL,
    Booking_Channel   VARCHAR(10) NOT NULL,
    Price             DECIMAL(10, 2) NOT NULL,
    Commission_Amount DECIMAL(10, 2) NOT NULL
);

CREATE TABLE Review (
    Review_ID      INT PRIMARY KEY,
    Appointment_ID INT NOT NULL,
    Rating         INT NOT NULL,
    Comments       TEXT
);

-- 2. ALTER TABLES (Constraints in Order)

ALTER TABLE Customer
    ADD CONSTRAINT uq_customer_phone UNIQUE (PhoneNumber);

ALTER TABLE Barber
    ADD CONSTRAINT uq_barber_phone UNIQUE (PhoneNumber);

ALTER TABLE Service
    ADD CONSTRAINT uq_service_name UNIQUE (ServiceName),
    ADD CONSTRAINT chk_duration CHECK (Duration_mins > 0);

ALTER TABLE Barber_Service
    ADD CONSTRAINT chk_bs_price CHECK (Price > 0),
    ADD CONSTRAINT chk_bs_commission_rate CHECK (Commission_Rate >= 0 AND Commission_Rate <= 100),
    ADD CONSTRAINT uq_barber_service_pair UNIQUE (Barber_ID, Service_ID),
    ADD CONSTRAINT fk_bs_barber
        FOREIGN KEY (Barber_ID) REFERENCES Barber(Barber_ID)
        ON DELETE CASCADE ON UPDATE CASCADE,
    ADD CONSTRAINT fk_bs_service
        FOREIGN KEY (Service_ID) REFERENCES Service(Service_ID)
        ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE Availability
    ADD CONSTRAINT chk_start_vs_end_time CHECK (StartTime < EndTime),
    ADD CONSTRAINT uq_barber_slot UNIQUE (Barber_ID, StartTime, EndTime),
    ADD CONSTRAINT fk_availability_barber
        FOREIGN KEY (Barber_ID) REFERENCES Barber(Barber_ID)
        ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE Appointment
    ADD CONSTRAINT fk_appointment_customer
        FOREIGN KEY (Customer_ID) REFERENCES Customer(Customer_ID)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    ADD CONSTRAINT fk_appointment_barber_service
        FOREIGN KEY (Barber_Service_ID) REFERENCES Barber_Service(Barber_Service_ID)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    ADD CONSTRAINT fk_appointment_availability
        FOREIGN KEY (Availability_ID) REFERENCES Availability(Availability_ID)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    ADD CONSTRAINT chk_appointment_status
        CHECK (Status IN ('completed', 'canceled', 'not attended', 'upcoming')),
    ADD CONSTRAINT chk_booking_channel
        CHECK (Booking_Channel IN ('phone', 'onsite')),
    ADD CONSTRAINT chk_appointment_price CHECK (Price >= 0),
    ADD CONSTRAINT chk_appointment_commission CHECK (Commission_Amount >= 0);

-- Allows canceled/not attended slots to be re-booked, while preventing double-booking active slots
CREATE UNIQUE INDEX uq_active_availability_slot
    ON Appointment (Availability_ID)
    WHERE Status IN ('upcoming', 'completed');

ALTER TABLE Review
    ADD CONSTRAINT chk_rating CHECK (Rating >= 0 AND Rating <= 10),
    ADD CONSTRAINT uq_review_appointment UNIQUE (Appointment_ID),
    ADD CONSTRAINT fk_review_appointment
        FOREIGN KEY (Appointment_ID) REFERENCES Appointment(Appointment_ID)
        ON DELETE CASCADE ON UPDATE CASCADE;