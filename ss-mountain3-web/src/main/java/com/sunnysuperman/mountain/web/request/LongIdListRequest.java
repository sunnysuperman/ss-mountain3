package com.sunnysuperman.mountain.web.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public class LongIdListRequest {
    @NotEmpty
    private List<Long> ids;

    public LongIdListRequest() {
        super();
    }

    public LongIdListRequest(@NotNull List<Long> ids) {
        super();
        this.ids = ids;
    }

    public List<Long> getIds() {
        return ids;
    }

    public void setIds(List<Long> ids) {
        this.ids = ids;
    }
}
