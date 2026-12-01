package com.projectx.backend.provider;

import com.projectx.backend.dto.CodeChefStats;

public interface CodeChefDataProvider {
    CodeChefStats fetchStats(String username);
    String getProviderName();
}
