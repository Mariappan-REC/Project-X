package com.projectx.backend.dto;

import com.projectx.backend.model.DataProvenance;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardResponse {
    private int totalSolved;
    private int totalVerifiedSolved;
    private int totalSampleSolved;
    private boolean hasVerifiedData;
    private int connectedPlatformsCount;
    private LeetCodeStats leetcode;
    private GeeksForGeeksStats geeksforgeeks;
    private CodeChefStats codechef;

    public DashboardResponse(int totalSolved, LeetCodeStats leetcode, GeeksForGeeksStats geeksforgeeks, CodeChefStats codechef) {
        this.totalSolved = totalSolved;
        this.leetcode = leetcode;
        this.geeksforgeeks = geeksforgeeks;
        this.codechef = codechef;

        int verified = 0;
        int sample = 0;
        int connected = 0;

        if (leetcode != null) {
            if (isVerified(leetcode.getProvenance())) {
                verified += leetcode.getSolved();
                connected++;
            } else {
                sample += leetcode.getSolved();
            }
        }
        if (geeksforgeeks != null) {
            if (isVerified(geeksforgeeks.getProvenance())) {
                verified += geeksforgeeks.getSolved();
                connected++;
            } else {
                sample += geeksforgeeks.getSolved();
            }
        }
        if (codechef != null) {
            if (isVerified(codechef.getProvenance())) {
                verified += codechef.getSolved();
                connected++;
            } else {
                sample += codechef.getSolved();
            }
        }

        this.totalVerifiedSolved = verified;
        this.totalSampleSolved = sample;
        this.hasVerifiedData = verified > 0;
        this.connectedPlatformsCount = connected;
    }

    private static boolean isVerified(DataProvenance provenance) {
        return provenance == DataProvenance.LIVE 
                || provenance == DataProvenance.IMPORTED 
                || provenance == DataProvenance.STALE;
    }
}
