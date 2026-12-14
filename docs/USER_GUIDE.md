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

1. Choose **New appointment** and select an existing customer or enter a new customer's details.
2. Select the barber, their service offering, a compatible slot, and **Phone** or **Onsite**. The default list shows current and future slots. Select **Include historical slots** for an intentional past-date booking.
3. Review the price and commission, then choose **Confirm booking**. If another operator books the slot or changes its time or pricing, refresh the choices and confirm the updated details.
4. To close a booking, select its upcoming row and choose the relevant status action. Revenue and commissions are realized when you mark the appointment **Completed**.

For date filters, enter `YYYY-MM-DD`. **Through** includes the chosen date. Clear both dates or select **All time** for the full history. For new availability, use `YYYY-MM-DD HH:mm`. Press **Alt+1** through **Alt+8** to switch workspaces, **F5** to refresh, or **Ctrl+,** to open connection settings. Press **Enter** or double-click to open appointment or review details from the relevant table.

## Service-first appointments

In **Appointments → List**, choose **New appointment**. Select an existing customer or switch to **New customer**. Then choose a service, one of its assigned barbers, and a compatible time slot. Use **Find** beside a selector to narrow its choices by name, or by phone for customers. Review the quoted price and commission before confirming.

In **Calendar**, choose a day from the week strip. Selecting an available interval keeps its barber and full interval and limits services to those that fit. **Browse all services** returns to the standard booking flow. Selecting an upcoming booking exposes reschedule and status actions. Completed bookings show their details. Use **Include historical slots** for an intentional booking in the past.

In **Financial reports**, **Filter rows** searches the breakdown. The totals and status counts still cover the applied date range.
