package com.projectx.backend.service;

import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.DashboardResponse;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    private final LeetCodeService leetCodeService;
    private final GeeksForGeeksService geeksForGeeksService;
    private final CodeChefService codeChefService;

    public DashboardService(
            LeetCodeService leetCodeService,
            GeeksForGeeksService geeksForGeeksService,
            CodeChefService codeChefService) {
        this.leetCodeService = leetCodeService;
        this.geeksForGeeksService = geeksForGeeksService;
        this.codeChefService = codeChefService;
    }

    private boolean isVerified(DataProvenance provenance) {
        return provenance == DataProvenance.LIVE 
                || provenance == DataProvenance.IMPORTED 
                || provenance == DataProvenance.STALE;
    }

    public DashboardResponse getDashboardData() {
        LeetCodeStats leetcode = leetCodeService.getStats();
        GeeksForGeeksStats geeksforgeeks = geeksForGeeksService.getStats();
        CodeChefStats codechef = codeChefService.getStats();

        int totalSolved = leetcode.getSolved() + geeksforgeeks.getSolved() + codechef.getSolved();

        int verifiedSolved = 0;
        int sampleSolved = 0;
        int connectedPlatforms = 0;

        if (isVerified(leetcode.getProvenance())) {
            verifiedSolved += leetcode.getSolved();
            connectedPlatforms++;
        } else {
            sampleSolved += leetcode.getSolved();
        }

        if (isVerified(geeksforgeeks.getProvenance())) {
            verifiedSolved += geeksforgeeks.getSolved();
            connectedPlatforms++;
        } else {
            sampleSolved += geeksforgeeks.getSolved();
        }

        if (isVerified(codechef.getProvenance())) {
            verifiedSolved += codechef.getSolved();
            connectedPlatforms++;
        } else {
            sampleSolved += codechef.getSolved();
        }

        boolean hasVerifiedData = verifiedSolved > 0;

        return DashboardResponse.builder()
                .totalSolved(totalSolved)
                .totalVerifiedSolved(verifiedSolved)
                .totalSampleSolved(sampleSolved)
                .hasVerifiedData(hasVerifiedData)
                .connectedPlatformsCount(connectedPlatforms)
                .leetcode(leetcode)
                .geeksforgeeks(geeksforgeeks)
                .codechef(codechef)
                .build();
    }
}
