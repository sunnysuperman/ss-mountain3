package com.sunnysuperman.mountain.lang.exception.service;

import com.sunnysuperman.mountain.lang.utils.Str;

public enum GenericServiceError implements ServiceErrorCode {
    UNKNOWN_ERROR("1"),

    ILLEGAL_ARGUMENT("2"),

    PERMISSION_DENIED("3"),

    DETAILED_MESSAGE("4"),

    SESSION_EXPIRES("5"),

    OPERATION_TOO_FREQUENT("6"),

    DATA_NOT_FOUND("7"),

    NEED_TO_UPGRADE("8");

    private final String code;

    GenericServiceError(String code) {
        this.code = code;
    }

    /** 由一到两位数字组成且数值大于零的编码为通用错误码。 */
    public static boolean isGenericErrorCode(String errorCode) {
        return errorCode != null && errorCode.length() <= 2 && Str.isNumeric(errorCode)
                && Integer.parseInt(errorCode) > 0;
    }

    @Override
    public String code() {
        return code;
    }
}
