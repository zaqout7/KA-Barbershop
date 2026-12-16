package com.kabarbershop.desktop;

import com.kabarbershop.database.AvailabilityDao;
import com.kabarbershop.database.BarberDao;
import com.kabarbershop.database.BarberServiceDao;
import com.kabarbershop.database.CustomerDao;
import com.kabarbershop.database.CatalogService;
import com.kabarbershop.database.SchedulingService;
import com.kabarbershop.database.ReviewService;
import com.kabarbershop.database.Database;
import com.kabarbershop.database.ReportingDao;
import com.kabarbershop.database.ReviewDao;
import com.kabarbershop.database.ServiceDao;
import com.kabarbershop.database.WorkingHoursService;
import com.kabarbershop.model.Barber;
import java.util.Comparator;
import java.util.List;

final class ShopData {
    final CatalogService catalog;
    final SchedulingService scheduler;
    final WorkingHoursService workingHours;
    final ReviewService reviewService;
    final CustomerDao customers;
    final BarberDao barbers;
    final ServiceDao services;
    final BarberServiceDao offerings;
    final AvailabilityDao availability;
    final ReviewDao reviews;
    final ReportingDao reports;

    ShopData(Database database) {
        catalog = new CatalogService(database);
        scheduler = new SchedulingService(database);
        workingHours = new WorkingHoursService(database);
        reviewService = new ReviewService(database);
        customers = new CustomerDao(database);
        barbers = new BarberDao(database);
        services = new ServiceDao(database);
        offerings = new BarberServiceDao(database);
        availability = new AvailabilityDao(database);
        reviews = new ReviewDao(database);
        reports = new ReportingDao(database);
    }

    static String barberName(Barber barber) {
        return barber.firstName() + " " + barber.lastName();
    }

    static List<ReportingDao.ScheduleEntry> latest(List<ReportingDao.ScheduleEntry> rows) {
        return rows.stream().sorted(Comparator.comparing(ReportingDao.ScheduleEntry::start)
                .thenComparingInt(entry -> entry.appointment().id()).reversed()).toList();
    }
}
