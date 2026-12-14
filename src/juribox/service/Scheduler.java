package juribox.service;

import juribox.model.*;
import juribox.model.Case.*;

import java.util.*;

/*
  Module: Greedy First-Fit Scheduling Algorithm & Multi-Tier Priority Queuing
  Member: Tanish
  Date: 14 November 2026 - 15 November 2026
  Topic: Greedy Algorithm, Multi-Tier Comparator, Resource Allocation
 */
public class Scheduler {
    private final ConflictChecker conflictChecker;
    private int scheduleIdCounter = 1000;

    public Scheduler(ConflictChecker conflictChecker) {
        this.conflictChecker = Objects.requireNonNull(conflictChecker, "ConflictChecker cannot be null.");
    }

    /**
     * Automatically assigns pending cases to available judges and courtrooms.
     * Returns the list of newly created Schedule assignments.
     */
    public List<Schedule> schedulePendingCases(List<Case> cases,
                                              Map<String, Judge> judgeMap,
                                              Map<String, Courtroom> courtroomMap,
                                              List<Schedule> existingSchedules,
                                              List<String> courtDates,
                                              int maxDailySlots) {
        return schedulePendingCases(cases, judgeMap, courtroomMap, existingSchedules, courtDates,
                maxDailySlots, new SchedulingStrategy.UrgencyFirstStrategy());
    }

    public List<Schedule> schedulePendingCases(List<Case> cases,
                                              Map<String, Judge> judgeMap,
                                              Map<String, Courtroom> courtroomMap,
                                              List<Schedule> existingSchedules,
                                              List<String> courtDates,
                                              int maxDailySlots,
                                              SchedulingStrategy strategy) {
        SchedulingStrategy activeStrategy = (strategy != null)
                ? strategy
                : new SchedulingStrategy.UrgencyFirstStrategy();
        List<Schedule> newlyScheduled = new ArrayList<>();

        // 1. Enqueue pending cases into a PriorityQueue ordered by the active SchedulingStrategy
        PriorityQueue<Case> pendingQueue = new PriorityQueue<>(activeStrategy.getCaseComparator());
        for (Case c : cases) {
            if (c.getStatus() == CaseStatus.PENDING) {
                pendingQueue.offer(c);
            }
        }
        if (pendingQueue.isEmpty()) return newlyScheduled;

        // 2. Pre-index judges by specialization, rooms by security tier, and existing schedules by date
        Map<CaseType, List<Judge>> judgesBySpec = new HashMap<>();
        for (Judge j : judgeMap.values()) {
            judgesBySpec.computeIfAbsent(j.getSpecialization(), k -> new ArrayList<>()).add(j);
        }

        List<Courtroom> standardRooms = new ArrayList<>();
        List<Courtroom> highSecurityRooms = new ArrayList<>();
        for (Courtroom cr : courtroomMap.values()) {
            if (cr.isHighSecurity()) {
                highSecurityRooms.add(cr);
            } else {
                standardRooms.add(cr);
            }
        }
        // Standard cases prefer standard rooms first to preserve high-security rooms for high-risk cases
        List<Courtroom> standardFirstRooms = new ArrayList<>(standardRooms.size() + highSecurityRooms.size());
        standardFirstRooms.addAll(standardRooms);
        standardFirstRooms.addAll(highSecurityRooms);

        Map<String, List<Schedule>> schedulesByDate = new HashMap<>();
        for (Schedule existing : existingSchedules) {
            schedulesByDate.computeIfAbsent(existing.getDate().toUpperCase(), k -> new ArrayList<>()).add(existing);
        }

        // 3. Poll cases in priority order and allocate earliest conflict-free slots
        while (!pendingQueue.isEmpty()) {
            Case caseObj = pendingQueue.poll();
            List<Judge> eligibleJudges = judgesBySpec.getOrDefault(
                    caseObj.getRequiredSpecialization(), Collections.emptyList());
            List<Courtroom> eligibleRooms = caseObj.requiresHighSecurity() ? highSecurityRooms : standardFirstRooms;

            if (eligibleJudges.isEmpty() || eligibleRooms.isEmpty()) {
                continue;
            }

            int duration = caseObj.getDurationSlots();
            dateLoop:
            for (String date : courtDates) {
                List<Schedule> daySchedules = schedulesByDate.getOrDefault(date.toUpperCase(), Collections.emptyList());
                for (Judge judge : eligibleJudges) {
                    for (Courtroom room : eligibleRooms) {
                        for (int startSlot = 1; startSlot <= (maxDailySlots - duration + 1); startSlot++) {
                            if (!judge.isAvailable(date, startSlot, duration)
                                    || !room.isAvailable(date, startSlot, duration)) {
                                continue;
                            }
                            if (conflictChecker.isAssignmentValid(
                                    caseObj, judge, room, date, startSlot, duration,
                                    daySchedules, null, maxDailySlots)) {
                                String scheduleId = "SCH-" + (++scheduleIdCounter);
                                Schedule schedule = new Schedule(scheduleId, caseObj.getCaseId(),
                                        judge.getJudgeId(), room.getCourtroomId(), date, startSlot, duration);

                                judge.bookSlots(date, startSlot, duration, scheduleId);
                                room.bookSlots(date, startSlot, duration, scheduleId);
                                caseObj.setStatus(CaseStatus.SCHEDULED);
                                caseObj.setAssignedScheduleId(scheduleId);

                                existingSchedules.add(schedule);
                                schedulesByDate.computeIfAbsent(date.toUpperCase(), k -> new ArrayList<>()).add(schedule);
                                newlyScheduled.add(schedule);
                                break dateLoop;
                            }
                        }
                    }
                }
            }
        }

        return newlyScheduled;
    }

    public void setScheduleIdCounter(int counter) {
        this.scheduleIdCounter = counter;
    }
}
