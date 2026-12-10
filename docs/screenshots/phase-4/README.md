# Phase 4 desktop screenshots

The packaged Swing application was captured under Xvfb against native PostgreSQL. The screens show the original academic seed. The dialogs were captured during the workflow tests, which also use temporary records created in the disposable database.

| Screen | 1280×720 |
| --- | --- |
| Overview | [Schedule and management shortcuts](01-overview-1280x720.png) |
| Appointments | [Search, filters, and booking actions](02-appointments-1280x720.png) |
| Customers | [Customer management and appointment history](03-customers-1280x720.png) |
| Barbers | [Barber records, assigned services, commissions, and schedule](04-barbers-1280x720.png) |
| Services | [Service catalog and barber pricing](05-services-1280x720.png) |
| Availability | [Window management and booking occupancy](06-availability-1280x720.png) |
| Financial reports | [Completed revenue, commissions, net revenue, and status counts](07-reports-1280x720.png) |
| Reviews | [Review management and average barber ratings](08-reviews-1280x720.png) |

| Workflow | Dialog |
| --- | --- |
| Customer creation | [Add customer](dialog-customer.png) |
| Destructive action | [Delete confirmation](dialog-delete.png) |
| Barber offerings | [Assign service](dialog-assignment.png) and [edit pricing](dialog-pricing.png) |
| Availability | [Add availability](dialog-availability.png) |
| Appointments | [Existing-customer booking](dialog-booking.png), [new-customer booking](dialog-new-customer-booking.png), and [reschedule](dialog-reschedule.png) |
| Reviews | [Add review](dialog-review.png) |
| Database | [Session settings](connection-settings.png) |

Run `scripts/verify-foundation.sh --business` to reproduce the captures in `target/desktop-screenshots/`.
