package com.sunnysuperman.mountain.lang.pagination;

import com.sunnysuperman.validation.api.Validated;
import com.sunnysuperman.validation.api.exception.ValidationsException;

/** 分页查询 **/
public class PageQuery implements Validated {
    private PageRequest page;

    @Override
    public final void validate() {
        if (page == null) {
            if (!allowPageRequestNull()) {
                throw new ValidationsException("page");
            }
        } else {
            if (page.getLimit() > maxLimit()) {
                throw new ValidationsException("page.limit");
            }
        }
        validateOthers();
    }

    public final void forPage(int pageNo, int limit) {
        page = new PageRequest(pageNo, limit);
    }

    public final void forPage(int limit) {
        forPage(1, limit);
    }

    public final <T> Page<T> forEmptyPageContent() {
        return Page.empty(page);
    }

    public PageRequest getPage() {
        return page;
    }

    public void setPage(PageRequest page) {
        this.page = page;
    }

    protected void validateOthers() {
        // nope
    }

    protected int maxLimit() {
        return 100;
    }

    protected boolean allowPageRequestNull() {
        return false;
    }
}
