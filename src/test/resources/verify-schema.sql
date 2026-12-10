-- Run immediately after the academic seed on a disposable cluster.
DO $$
DECLARE
    actual_counts bigint[];
    constraint_counts bigint[];
BEGIN
    SELECT ARRAY[
        (SELECT count(*) FROM customer), (SELECT count(*) FROM barber),
        (SELECT count(*) FROM service), (SELECT count(*) FROM barber_service),
        (SELECT count(*) FROM availability), (SELECT count(*) FROM appointment),
        (SELECT count(*) FROM review)
    ] INTO actual_counts;
    IF actual_counts IS DISTINCT FROM ARRAY[5, 5, 5, 6, 7, 8, 5]::bigint[] THEN
        RAISE EXCEPTION 'Unexpected seed counts: %', actual_counts;
    END IF;
    IF (SELECT count(*) FROM pg_tables WHERE schemaname = 'public') <> 7 THEN
        RAISE EXCEPTION 'Expected exactly seven application tables';
    END IF;

    SELECT ARRAY[
        count(*) FILTER (WHERE contype = 'p'), count(*) FILTER (WHERE contype = 'f'),
        count(*) FILTER (WHERE contype = 'u'), count(*) FILTER (WHERE contype = 'c')
    ] INTO constraint_counts
    FROM pg_constraint
    WHERE connamespace = 'public'::regnamespace AND convalidated;
    IF constraint_counts IS DISTINCT FROM ARRAY[7, 7, 6, 9]::bigint[] THEN
        RAISE EXCEPTION 'Unexpected primary key, foreign key, unique, and check counts: %', constraint_counts;
    END IF;
    IF (SELECT array_agg(status ORDER BY appointment_id) FROM appointment WHERE availability_id = 2)
            IS DISTINCT FROM ARRAY['canceled', 'upcoming']::varchar[] THEN
        RAISE EXCEPTION 'Expected canceled and upcoming bookings on the same slot';
    END IF;
    RAISE NOTICE 'Verified seven tables, seed counts %, and validated constraint counts %',
        actual_counts, constraint_counts;
END
$$;

BEGIN;

CREATE FUNCTION pg_temp.expect_violation(statement text, expected_state text, expected_name text)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    actual_state text;
    actual_name text;
BEGIN
    EXECUTE statement;
    RAISE EXCEPTION 'Expected constraint % but the statement succeeded', expected_name;
EXCEPTION WHEN integrity_constraint_violation THEN
    GET STACKED DIAGNOSTICS actual_state = RETURNED_SQLSTATE, actual_name = CONSTRAINT_NAME;
    IF actual_state <> expected_state OR actual_name <> expected_name THEN
        RAISE EXCEPTION 'Expected % %, got % %', expected_state, expected_name, actual_state, actual_name;
    END IF;
END
$$;

DO $$
BEGIN
    PERFORM pg_temp.expect_violation('UPDATE customer SET customer_id = 1 WHERE customer_id = 2',
        '23505', 'customer_pkey');
    PERFORM pg_temp.expect_violation('UPDATE customer SET phonenumber = (SELECT phonenumber FROM customer WHERE customer_id = 1) WHERE customer_id = 2',
        '23505', 'uq_customer_phone');
    PERFORM pg_temp.expect_violation('UPDATE service SET duration_mins = 0 WHERE service_id = 1',
        '23514', 'chk_duration');
    PERFORM pg_temp.expect_violation('UPDATE barber_service SET commission_rate = 101 WHERE barber_service_id = 1',
        '23514', 'chk_bs_commission_rate');
    PERFORM pg_temp.expect_violation('UPDATE availability SET endtime = starttime WHERE availability_id = 1',
        '23514', 'chk_start_vs_end_time');
    PERFORM pg_temp.expect_violation('UPDATE appointment SET customer_id = 999 WHERE appointment_id = 1',
        '23503', 'fk_appointment_customer');
    PERFORM pg_temp.expect_violation('DELETE FROM customer WHERE customer_id = 1',
        '23503', 'fk_appointment_customer');
    PERFORM pg_temp.expect_violation('UPDATE appointment SET status = ''invalid'' WHERE appointment_id = 1',
        '23514', 'chk_appointment_status');
    PERFORM pg_temp.expect_violation('UPDATE appointment SET booking_channel = ''online'' WHERE appointment_id = 1',
        '23514', 'chk_booking_channel');
    PERFORM pg_temp.expect_violation('UPDATE appointment SET price = -1 WHERE appointment_id = 1',
        '23514', 'chk_appointment_price');
    PERFORM pg_temp.expect_violation('UPDATE appointment SET status = ''upcoming'' WHERE appointment_id = 6',
        '23505', 'uq_active_availability_slot');
    PERFORM pg_temp.expect_violation('UPDATE review SET rating = 11 WHERE review_id = 1',
        '23514', 'chk_rating');
    PERFORM pg_temp.expect_violation('INSERT INTO review VALUES (900, 1, 9, NULL)',
        '23505', 'uq_review_appointment');
    RAISE NOTICE 'Confirmed 13 constraint rejections, including the partial unique index';
END
$$;

-- Document behavior allowed by the original schema. Roll back all probes.
INSERT INTO availability VALUES (900, 1, '2026-12-01 09:15', '2026-12-01 09:20');
INSERT INTO appointment VALUES (900, 1, 3, 900, 'upcoming', 'phone', 1.00, 2.00);
INSERT INTO appointment VALUES (901, 1, 1, 7, 'upcoming', 'phone', 20.00, 8.00);
INSERT INTO review VALUES (900, 900, 8, NULL);
DELETE FROM appointment WHERE appointment_id = 1;
DO $$
BEGIN
    IF EXISTS (SELECT FROM review WHERE appointment_id = 1) THEN
        RAISE EXCEPTION 'Deleting an appointment should cascade to its review';
    END IF;
    RAISE NOTICE 'Confirmed review cascade and documented unchecked cross-table rules';
END
$$;
ROLLBACK;
