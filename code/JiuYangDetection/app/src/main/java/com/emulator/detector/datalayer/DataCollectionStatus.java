package com.emulator.detector.datalayer;

/**
 * 数据收集状态枚举
 * 用于标记数据的收集状态，检测方法可以据此判断数据是否可信
 */
public enum DataCollectionStatus {
    /** 数据收集成功 */
    SUCCESS,
    /** 数据收集失败 - 权限不足 */
    PERMISSION_DENIED,
    /** 数据收集失败 - 其他错误 */
    ERROR,
    /** 数据不存在 */
    NOT_AVAILABLE
}
