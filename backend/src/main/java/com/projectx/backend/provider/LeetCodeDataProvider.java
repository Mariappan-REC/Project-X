package com.projectx.backend.provider;

import com.projectx.backend.dto.LeetCodeStats;

public interface LeetCodeDataProvider {
    LeetCodeStats fetchStats(String username) throws Exception;
    String getProviderName();
}
