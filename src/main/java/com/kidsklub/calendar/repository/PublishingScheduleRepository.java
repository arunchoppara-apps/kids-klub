package com.kidsklub.calendar.repository;

import com.kidsklub.calendar.domain.PublishingSchedule;
import com.kidsklub.calendar.domain.ScheduleStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublishingScheduleRepository extends JpaRepository<PublishingSchedule, Long> {

    List<PublishingSchedule> findByStatusAndUploadAtLessThanEqualOrderByUploadAtAsc(
            ScheduleStatus status, Instant uploadAt);

    List<PublishingSchedule> findByChannelIdAndSlotAtBetweenOrderBySlotAtAsc(
            Long channelId, Instant from, Instant to);
}