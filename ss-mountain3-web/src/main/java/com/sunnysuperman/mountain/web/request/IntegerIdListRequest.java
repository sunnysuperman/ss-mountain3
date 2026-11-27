package com.sunnysuperman.mountain.web.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public class IntegerIdListRequest {
    @NotEmpty
    private List<Integer> ids;

    public IntegerIdListRequest() {
        super();
    }

    public IntegerIdListRequest(@NotNull List<Integer> ids) {
        super();
        this.ids = ids;
    }

    public List<Integer> getIds() {
        return ids;
    }

    public void setIds(List<Integer> ids) {
        this.ids = ids;
    }
}
