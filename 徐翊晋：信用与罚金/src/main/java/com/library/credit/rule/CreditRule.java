package com.library.credit.rule;

public final class CreditRule {
    public static final int MIN_SCORE = 0;
    public static final int MAX_SCORE = 100;
    public static final int ON_TIME_CHANGE = 2;
    public static final int LATE_CHANGE = -5;

    private CreditRule() {
    }

    public static int changeForReturn(int overdueDays) {
        return overdueDays > 0 ? LATE_CHANGE : ON_TIME_CHANGE;
    }

    public static int applyChange(int currentScore, int change) {
        return Math.max(MIN_SCORE, Math.min(MAX_SCORE, currentScore + change));
    }

    public static String levelFor(int score) {
        if (score >= 90) {
            return "优秀";
        }
        if (score >= 75) {
            return "良好";
        }
        if (score >= 60) {
            return "警示";
        }
        return "受限";
    }

    public static String levelCssClassFor(int score) {
        if (score >= 90) {
            return "level-excellent";
        }
        if (score >= 75) {
            return "level-good";
        }
        if (score >= 60) {
            return "level-warning";
        }
        return "level-restricted";
    }

    public static String changeTypeLabel(int changeType) {
        switch (changeType) {
            case 1:
                return "逾期扣分";
            case 2:
                return "按时归还加分";
            case 3:
                return "缴清罚金恢复";
            case 4:
                return "预约违约扣分";
            case 5:
                return "管理员调整";
            default:
                return "其他变动";
        }
    }
}