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

1. In **Appointments**, choose **New appointment** from Calendar or List. Select an existing customer or switch to **New customer**. Type directly in the customer, service, or barber selection to search. Customer search also accepts phone numbers. Use the arrow keys and Enter to choose a match.
2. Select the service, an assigned barber, and a compatible slot. When a field has one valid choice, the form fills it in. The channel starts at **Onsite** and can be changed to **Phone**.
3. Review the slot, price, and commission, then choose **Confirm booking**. Open **Advanced options** to include historical slots or refresh after a slot or price changes.
4. Select an upcoming appointment in **List** or **Calendar** to manage its status. Revenue and commissions are realized when you mark the appointment **Completed**.

Appointments opens on today's calendar in Asia/Hebron. Select a day in the week strip or use **Today** to return to the current day. Selecting an available interval opens booking with that barber and interval filled in. **Browse all services** returns to the standard booking flow. Select an occupied interval to open its details and available actions, or select a gap to add availability. Each appointment reserves its entire availability window.

## Availability and working hours

Use the date and time controls to enter one window. The start defaults to the next shop minute when there are seconds remaining, and a calendar selection supplies both ends. Select a preset duration or enter a custom number of minutes. You can also adjust **Ends** directly.

Select **Create a batch from working hours** to split the **Selected interval** or repeat the same hours for **Today**, **This week**, **Next week**, or a **Custom range**. Weeks run Monday through Sunday. Clear individual weekdays to skip them. Repeated hours that end before their start finish the following day. The form shows the number of slots and any unused time as you edit. Review the summary and choose **Save** once. An overlap on any day rejects the entire batch.

For table date filters, enter a date as `YYYY-MM-DD`. **Through** includes the chosen date. Press **Alt+1** through **Alt+8** to switch workspaces, **F5** to refresh, or **Ctrl+,** to open connection settings. Press **Enter** or double-click to open appointment or review details from the relevant table.

In **Financial reports**, **Filter rows** searches the breakdown. The totals and status counts still cover the applied date range.
