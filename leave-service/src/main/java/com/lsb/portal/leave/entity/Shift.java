package com.lsb.portal.leave.entity;

// Half of a working day. A leave runs from (startDate, startShift) to (endDate, endShift),
// both ends included: MORNING→MORNING on one day is half a day, MORNING→AFTERNOON is a full day.
public enum Shift {
    MORNING,
    AFTERNOON
}
