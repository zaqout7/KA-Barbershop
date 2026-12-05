INSERT INTO Customer (Customer_ID, FName, LName, PhoneNumber) VALUES
(1, 'Ahmad', 'Hassan', '0599111222'),
(2, 'Omar', 'Khaled', '0599222333'),
(3, 'Yousef', 'Mansour', '0599333444'),
(4, 'Tariq', 'Saleh', '0599444555'),
(5, 'Sami', 'Nasser', '0599555666');

INSERT INTO Barber (Barber_ID, FName, LName, PhoneNumber) VALUES
(1, 'Rami', 'Haddad', '0598111111'),
(2, 'Fadi', 'Abed', '0598222222'),
(3, 'Zaid', 'Qasem', '0598333333'),
(4, 'Nabil', 'Odeh', '0598444444'),
(5, 'Karim', 'Darwish', '0598555555');

INSERT INTO Service (Service_ID, ServiceName, Duration_mins) VALUES
(1, 'Classic Haircut', 30),
(2, 'Beard Trim', 15),
(3, 'Haircut & Beard Combo', 45),
(4, 'Hot Towel Shave', 20),
(5, 'Hair Wash & Styling', 25);

INSERT INTO Barber_Service (Barber_Service_ID, Barber_ID, Service_ID, Price, Commission_Rate) VALUES
(1, 1, 1, 20.00, 40.00),
(2, 1, 2, 10.00, 40.00),
(3, 2, 1, 25.00, 45.00),
(4, 3, 3, 35.00, 50.00),
(5, 4, 4, 15.00, 35.00),
(6, 5, 5, 18.00, 40.00);

INSERT INTO Availability (Availability_ID, Barber_ID, StartTime, EndTime) VALUES
(1, 1, '2026-12-01 09:00:00', '2026-12-01 09:30:00'),
(2, 1, '2026-12-01 10:00:00', '2026-12-01 10:30:00'),
(3, 2, '2026-12-01 11:00:00', '2026-12-01 11:30:00'),
(4, 3, '2026-12-01 12:00:00', '2026-12-01 12:45:00'),
(5, 4, '2026-12-01 13:00:00', '2026-12-01 13:20:00'),
(6, 5, '2026-12-01 14:00:00', '2026-12-01 14:25:00'),
(7, 1, '2026-12-02 09:00:00', '2026-12-02 09:30:00');

INSERT INTO Appointment (Appointment_ID, Customer_ID, Barber_Service_ID, Availability_ID, Status, Booking_Channel, Price, Commission_Amount) VALUES
(1, 1, 1, 1, 'completed',    'phone',  20.00,  8.00),
(2, 2, 3, 3, 'completed',    'onsite', 25.00, 11.25),
(3, 3, 4, 4, 'completed',    'phone',  35.00, 17.50),
(4, 4, 5, 5, 'completed',    'onsite', 15.00,  5.25),
(5, 5, 6, 6, 'completed',    'phone',  18.00,  7.20),
(6, 1, 2, 2, 'canceled',     'phone',  10.00,  4.00),
(7, 2, 1, 2, 'upcoming',     'onsite', 20.00,  8.00),
(8, 3, 1, 7, 'not attended', 'phone',  20.00,  8.00);

INSERT INTO Review (Review_ID, Appointment_ID, Rating, Comments) VALUES
(1, 1, 9,  'Clean fade and right on time.'),
(2, 2, 8,  'Great haircut, very professional.'),
(3, 3, 10, 'Best haircut and beard combo in town.'),
(4, 4, 8,  'Relaxing hot towel shave.'),
(5, 5, 9,  'Awesome styling, will definitely return.');