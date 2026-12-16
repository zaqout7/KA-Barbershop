# KA-Barbershop user guide

Use the sidebar to switch workspaces. Click a row before editing it or opening details. The app confirms destructive actions and keeps the form open when a save fails. All money is shown in ILS. Use the shop's `Asia/Hebron` local time for schedules and bookings.

| Workspace | What you can do |
| --- | --- |
| Overview | Select a date for daily counts, the schedule, and barber workload. Open booking, customer, and availability forms. Recent appointments cover all dates. |
| Appointments | Search and filter bookings. Add appointments, reschedule upcoming ones, or mark them completed, canceled, or not attended. |
| Customers | Add and edit contact details, inspect booking history, and delete a customer when no appointment refers to the record. |
| Barbers | Manage barber records, assign services, set barber-specific pricing, and review schedules. |
| Services | Maintain service names and durations, see which barbers offer each service, and edit the selected offering's price or rate. |
| Availability | Add windows for each barber. Windows must have an end after the start and cannot overlap for one barber. A window used in an appointment retains its time. |
| Financial reports | Review completed revenue, commissions, net revenue, and status counts. Apply a date range or choose **All time**. |
| Reviews | Review completed appointments once each, enter a rating from 0 to 10, and see barber averages. |

## Book an appointment

## Book an appointment

- In **Appointments → Calendar**, select a green interval. The barber and time appear at the top. Search for the customer, select a service if there is more than one, and choose **Confirm booking**. The service list shows price and duration.
- From **New appointment**, choose the customer, service, eligible barber, then a compatible time. Times are ordered earliest first. On the **Customers** screen, use **Book appointment** to carry over the selected customer.
- Type a customer’s name, phone number, or ID directly into the selector. Use the arrows and Enter to select a matching result. Escape closes the dropdown. Select all and Delete to clear the query. Use **New customer** to register a contact during booking. If the same phone is already saved, choose **Use existing customer**.
- The booking channel starts at **Onsite**. Use **Advanced options** for **Phone**, date filtering, historical slots, or refreshed choices. A booking always needs confirmation. Upcoming appointments can be rescheduled or updated from List and Calendar. Completed appointments realize revenue and commission.

A booking reserves its entire linked interval. When a service needs more time than a selected interval and the following intervals are adjacent and unused, the app shows the longer reservation before confirmation. It keeps any unused tail available. Intervals with any appointment history are protected from combining or splitting.

## Working hours

A fresh managed database gives each existing barber 30 calendar days of availability with varied hours in Asia/Hebron. Friday starts closed. Hours are generated once. The **Add barber** dialog can generate the same 30-day schedule for a new barber. That option can be turned off in the dialog or saved as a preference from **Working hours → Advanced options**.

1. Open **Availability → Working hours**. Apply to all barbers or tick the barbers you want.
2. Choose **Today**, **Next 7 days**, **Next 30 days**, or a custom range. Tick the days you want open. A closing time earlier than opening continues into the next day.
3. Choose an hours preset or type your opening and closing times. Check the live summary and choose **Save working hours**.
4. The save fills free time around existing intervals and reports how many slots were added. Choose **Only barbers with no saved availability** under **Advanced options** if setting up previously unscheduled barbers. Existing databases and manually removed intervals stay as they were unless you explicitly add working hours.

Use **Add availability** for an individual exception. Selecting a calendar gap supplies the barber and times. The individual editor also keeps the existing custom-duration batch mode with all-or-nothing overlap checks.

## Dates and times

Use the calendar icon to pick a date or type a year-first date such as `2026-12-01` or `2026-12-1`. Dates normalize to `YYYY-MM-DD`. The picker offers Today, Tomorrow, and In 7 days. **Go to date** opens the same picker from the appointment calendar. For table filters, **Through** includes the whole selected day.

Type hours using `9`, `900`, `0900`, `9:00`, `09:00`, `9 AM`, `9:00 PM`, or `18:30`. Without AM or PM, hours use the 24-hour clock. Three and four digits mean hours followed by two minute digits. Enter or Tab normalizes valid input to 24-hour time. Existing seconds and up to six fractional digits are retained when editing a precise record. The dropdown offers quarter-hour times. In booking and rescheduling, typing a time searches existing slots.

Press **Alt+1** through **Alt+8** to switch workspaces, **F5** to refresh, or **Ctrl+,** to open connection settings. Press **Enter** or double-click to open appointment or review details from the relevant table.

In **Financial reports**, **Filter rows** searches the breakdown. The totals and status counts still cover the applied date range.
