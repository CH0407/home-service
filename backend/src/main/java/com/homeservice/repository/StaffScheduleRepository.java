package com.homeservice.repository;

import com.homeservice.entity.StaffSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** 服务人员排班仓储。 */
public interface StaffScheduleRepository extends JpaRepository<StaffSchedule, Long> {

    List<StaffSchedule> findByStaffIdAndWorkDateOrderByStartTimeAsc(Long staffId, LocalDate workDate);

    List<StaffSchedule> findByStaffIdAndWorkDateBetweenOrderByWorkDateAscStartTimeAsc(
            Long staffId, LocalDate from, LocalDate to);

    boolean existsByStaffIdAndWorkDateAndStartTime(Long staffId, LocalDate workDate, LocalTime startTime);

    List<StaffSchedule> findByWorkDateBetweenOrderByWorkDateAscStartTimeAsc(LocalDate from, LocalDate to);
}
