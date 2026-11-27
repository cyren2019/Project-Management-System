package com.company.pms.milestone.domain;

import lombok.Data;

@Data
public class MilestoneStats {

    private Long total;
    private Long done;

    public int totalInt() {
        return total == null ? 0 : total.intValue();
    }

    public int doneInt() {
        return done == null ? 0 : done.intValue();
    }
}
