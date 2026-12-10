# Phase 5 desktop screenshots

These captures show the packaged Swing app under Xvfb against disposable native PostgreSQL. The screens use the original academic seed. The dialogs also show records entered during the regression suite.

| Screen | 980×620 | 1280×720 | 1600×900 | 1920×1080 |
| --- | --- | --- | --- | --- |
| Overview | [980×620](01-overview-980x620.png) | [1280×720](01-overview-1280x720.png) | [1600×900](01-overview-1600x900.png) | [1920×1080](01-overview-1920x1080.png) |
| Appointments | [980×620](02-appointments-980x620.png) | [1280×720](02-appointments-1280x720.png) | [1600×900](02-appointments-1600x900.png) | [1920×1080](02-appointments-1920x1080.png) |
| Customers | [980×620](03-customers-980x620.png) | [1280×720](03-customers-1280x720.png) | [1600×900](03-customers-1600x900.png) | [1920×1080](03-customers-1920x1080.png) |
| Barbers | [980×620](04-barbers-980x620.png) | [1280×720](04-barbers-1280x720.png) | [1600×900](04-barbers-1600x900.png) | [1920×1080](04-barbers-1920x1080.png) |
| Services | [980×620](05-services-980x620.png) | [1280×720](05-services-1280x720.png) | [1600×900](05-services-1600x900.png) | [1920×1080](05-services-1920x1080.png) |
| Availability | [980×620](06-availability-980x620.png) | [1280×720](06-availability-1280x720.png) | [1600×900](06-availability-1600x900.png) | [1920×1080](06-availability-1920x1080.png) |
| Financial reports | [980×620](07-reports-980x620.png) | [1280×720](07-reports-1280x720.png) | [1600×900](07-reports-1600x900.png) | [1920×1080](07-reports-1920x1080.png) |
| Reviews | [980×620](08-reviews-980x620.png) | [1280×720](08-reviews-1280x720.png) | [1600×900](08-reviews-1600x900.png) | [1920×1080](08-reviews-1920x1080.png) |

## Workflow dialogs

- [Assignment](dialog-assignment.png)
- [Availability](dialog-availability.png)
- [Booking](dialog-booking.png)
- [Customer](dialog-customer.png)
- [Delete](dialog-delete.png)
- [Historical slot](dialog-historical-slot.png)
- [New customer booking](dialog-new-customer-booking.png)
- [Pricing](dialog-pricing.png)
- [Reschedule](dialog-reschedule.png)
- [Review](dialog-review.png)
- [Connection settings](connection-settings.png)

Run `scripts/verify-foundation.sh --qa` to reproduce the captures in `target/desktop-screenshots/`. The runner also captures each indexed dialog in the workspace at all four window sizes.
