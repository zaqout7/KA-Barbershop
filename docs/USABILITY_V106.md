# Receptionist walkthrough for v1.0.6

The walkthrough used the published v1.0.5 app and the v1.0.6 build against separate disposable PostgreSQL databases loaded from the same academic SQL. The shop clock was fixed to 1 December 2026. Mouse clicks were sent through Java AWT Robot. Field counts include each field changed or selected for the task. Characters count what the operator typed. Enter, Tab, and selection shortcuts are outside the mouse and character counts. Each task starts on the named screen or with the named dialog open where stated.

| Workflow | v1.0.5 fields / clicks / characters | v1.0.6 fields / clicks / characters |
| --- | ---: | ---: |
| First launch after starting the application | 0 / 0 / 0 | 0 / 0 / 0 |
| Book an existing customer in Calendar | 2 / 5 / 5 | 2 / 5 / 5 |
| Add a customer from Customers | 3 / 5 / 21 | 3 / 5 / 21 |
| Add six working mornings for one barber | 5 / 20 / 0 | 7 / 13 / 5 |
| Add the same hours for five barbers | 25 / 100 / 0 | 5 / 10 / 5 |
| Change Overview to tomorrow | 1 / 2 / 10 | 1 / 2 / 0 |
| Change the start time in the open availability editor | 1 / 6 / 0 | 1 / 1 / 1 |
| Find an existing customer in the open booking dialog | 1 / 1 / 5 | 1 / 1 / 5 |
| Reschedule an upcoming appointment already selected in List | 1 / 4 / 0 | 1 / 4 / 0 |

The hours benchmark saved 08:30–10:00 for Monday through Thursday, Saturday, and Sunday in the same week. It used the existing spinner arrows for v1.0.5 and keyboard entry plus calendar selection for v1.0.6. The one-barber v1.0.6 run used custom date endpoints to match the original week, which added fields while reducing clicks. The all-barbers run reduced the number of dialogs from five to one. The managed startup test counted actions after launching the app. v1.0.6 also verifies that a first-launch booking can be saved from the generated schedule.

Calendar booking had the same interaction count for this sample. The newer dialog removes the editable barber and time fields from the quick path and shows compatible service durations and prices. Manual tests also exercised actual keyboard input, Ctrl+A, Backspace, Delete, copy and paste, Tab, Enter, Escape, and mouse selection. An unmatched search kept the booking unsubmitted.

## Issues found and addressed

- The calendar booking form repeated a barber and time the operator had already chosen. The quick form now displays them as a summary. Booking from a customer record also carries over that customer.
- The date controls required keyboard entry, and time entry conformed to the old spinner format. The fields now offer date and time pickers and accept unambiguous natural time input.
- Six daily windows had to be configured separately for each barber. One Working hours form now saves a shared schedule, reports the planned slots, and fills free time around existing records.
- A service could appear impossible to book when adjacent free intervals were individually too short. Booking can now use adjacent unused intervals in the same transaction. Windows with appointment history are protected.
- A different phone-number format could hide a duplicate contact. Booking offers the existing customer and the application validates the normalized number again inside the write transaction.

## Boundaries

The initial schedule covers 30 calendar days. The app never extends it automatically. A Working hours save applies the same opening and closing times to all selected barbers and days. Existing bookings retain their stored prices, commissions, and linked intervals. Legacy interval overlaps or customer conflicts can limit the offered times even when some shorter pieces of a day remain free.

The before-and-after visual comparison uses Linux/Xvfb. Windows GitHub Actions checks the offline package, startup and managed PostgreSQL. The desktop capture and Robot measurements were performed in Linux. [Screenshots](screenshots/v1.0.6/README.md)
