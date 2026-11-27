package com.sunnysuperman.mountain.randomid.repository;

import java.time.Instant;

import com.sunnysuperman.mountain.randomid.PopSegmentsResult;

public interface RandomIdRepository {
    PopSegmentsResult popSegments(int bits, int num, Instant date);
}
