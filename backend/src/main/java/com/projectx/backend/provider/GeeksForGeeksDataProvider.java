package com.projectx.backend.provider;

import com.projectx.backend.dto.GeeksForGeeksStats;

public interface GeeksForGeeksDataProvider {
    GeeksForGeeksStats fetchStats(String username);
    String getProviderName();
}
