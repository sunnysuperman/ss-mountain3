package com.sunnysuperman.mountain.web.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public class StringIdListRequest {
    @NotEmpty
    private List<String> ids;

    public StringIdListRequest() {
        super();
    }

    public StringIdListRequest(@NotNull List<String> ids) {
        super();
        this.ids = ids;
    }

    public List<String> getIds() {
        return ids;
    }

    public void setIds(List<String> ids) {
        this.ids = ids;
    }
}
