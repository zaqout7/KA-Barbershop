# Eight-minute demonstration

## Prepare beforehand

- Create a disposable database such as `ka_barbershop_demo` and load the original scripts in order. Use the demo database URL throughout. This preserves the separate seed database and lets you repeat the demo with a fresh copy. [Database setup](DATABASE_SETUP.md)
- Write down a future shop date and a 45-minute window for that date, for example `09:00` to `09:45`. Use `YYYY-MM-DD HH:mm` in the app. Choose a date at least one day ahead to keep the slot visible throughout the demonstration.
- Bring up KA-Barbershop and keep the demo account details handy. Do not show passwords while sharing your screen.

| Time | Demonstration |
| --- | --- |
| 0:00–1:00 | Select **Database settings**, enter the disposable URL, and connect. Open **Financial reports → All time**. With a fresh seed you should see ILS 113.00 sales, ILS 49.20 commissions, and ILS 63.80 net. |
| 1:00–2:00 | In **Customers**, choose **Add customer**. Create `Demo Customer` with an unused sample phone such as `01030000701`. Try the same phone a second time to show duplicate rejection, then cancel that form. |
| 2:00–3:30 | In **Barbers**, add `Demo Barber` with a different unused sample phone, such as `01030000702`. In **Services**, add `Demo Cut` for `30` minutes. Select it and choose **Assign to barber**. Choose Demo Barber, set price to `40.00` ILS and commission rate to `25`, then assign it. |
| 3:30–4:30 | In **Availability**, add the 45-minute window for Demo Barber. Optionally try an overlapping 15-minute window and show the error. Cancel the rejected form. |
| 4:30–5:45 | In **Appointments**, choose **New appointment**. Select Demo Customer, Demo Barber, Demo Cut, the future window, and **Onsite**. Leave **Include historical slots** clear. Show the ILS 40.00 quote and ILS 10.00 commission, then confirm. |
| 5:45–6:30 | Open **New appointment** again with the same selections. The occupied slot should be absent. Close the form. Select the saved upcoming booking for Demo Customer, choose **Complete**, and confirm. Explain that you are simulating the end of the visit for the demo. |
| 6:30–7:15 | Return to **Financial reports → All time**. The fresh-seed demonstration should show ILS 153.00 sales, ILS 59.20 commissions, and ILS 93.80 net. The new completed appointment added ILS 40.00 sales and ILS 10.00 commission. |
| 7:15–8:00 | In **Reviews**, choose **Add review**, select the completed Demo Customer appointment, and save a rating of `9`. Reopen **Add review** to show that the same appointment is no longer offered. |

If the demo database already has edits, note its financial totals before you start and demonstrate the same increases. When a saved appointment is hard to find, use **All time** and search `Demo Customer`. Finish by showing the seven-table ERD and the booking transaction in `SchedulingService` and `Database`. [Viva guide](VIVA_GUIDE.md)
