package com.sunnysuperman.mountain.lang.pagination;

import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.validation.api.Validated;
import com.sunnysuperman.validation.api.exception.ValidationsException;

/** 下拉分页查询 **/
public class PullPageQuery implements Validated {
    private PullPageRequest pullPage;

    @Override
    public final void validate() {
        if (pullPage == null) {
            if (!allowPullPageRequestNull()) {
                throw new ValidationsException("pullPage");
            }
        } else {
            if (pullPage.getLimit() > maxLimit()) {
                throw new ValidationsException("pullPage.limit");
            }
        }
        validateOthers();
    }

    public final void forPullPage(String marker, int limit) {
        pullPage = new PullPageRequest(Str.emptyToNull(marker), limit);
    }

    public final void forPullPage(int limit) {
        forPullPage(null, limit);
    }

    public final <T> PullPage<T> forEmptyPullPageContent() {
        return PullPage.empty();
    }

    public PullPageRequest getPullPage() {
        return pullPage;
    }

    public void setPullPage(PullPageRequest pullPage) {
        this.pullPage = pullPage;
    }

    protected void validateOthers() {
        // nope
    }

    protected int maxLimit() {
        return 100;
    }

    protected boolean allowPullPageRequestNull() {
        return false;
    }
}
