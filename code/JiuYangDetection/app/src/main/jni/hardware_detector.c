#include <jni.h>
#include <stdio.h>
#include <signal.h>
#include <setjmp.h>
#include <stdint.h>
#include <stdlib.h>
#include <time.h>
#include <string.h>
#include <unistd.h>
#include <sys/time.h>

// 全局变量用于信号处理和资源释放
static sigjmp_buf buf;
static volatile sig_atomic_t sig_caught = 0;
static void *g_memory = NULL; // 用于信号处理中的内存释放

/**
 * @brief
 *
 */
static void catch_signal(int signum)
{
    if (signum == SIGBUS || signum == SIGSEGV)
    {
        sig_caught = 1;
    }
    // 从信号处理中长跳转，恢复执行
    siglongjmp(buf, 1);
}

/**
 * 安装信号处理器
 */
static void setup_signal_handler()
{
    struct sigaction sa;
    sa.sa_handler = catch_signal;
    sigemptyset(&sa.sa_mask);
    sa.sa_flags = 0;
    sigaction(SIGBUS, &sa, NULL);
    sigaction(SIGSEGV, &sa, NULL);
}

/**
 * 恢复默认信号处理
 */
static void restore_signal_handler()
{
    struct sigaction sa;
    sa.sa_handler = SIG_DFL;
    sigemptyset(&sa.sa_mask);
    sa.sa_flags = 0;
    sigaction(SIGBUS, &sa, NULL);
    sigaction(SIGSEGV, &sa, NULL);
}

/**
 * 测试未对齐访问是否触发 SIGBUS
 * @return 1 表示触发（真实设备特征），0 表示未触发
 */
static int test_unaligned_signal()
{
    sig_caught = 0;
    setup_signal_handler();

    // 分配内存，确保指针对齐
    g_memory = malloc(1024);
    if (!g_memory)
    {
        restore_signal_handler();
        return 0;
    }

    // 设置跳转点
    if (sigsetjmp(buf, 1) == 0)
    {
        // 第一次执行到这里
        // 创建未对齐指针（偏移1字节）
        uint32_t *unaligned_ptr = (uint32_t *)((char *)g_memory + 1);

        // 执行未对齐访问，可能触发信号
        *unaligned_ptr = 0x12345678;
        volatile uint32_t val = *unaligned_ptr; // 使用volatile防止优化
        (void)val;                              // 避免未使用警告

        // 如果没有触发信号，则正常执行到这里，然后主动跳转以返回
        siglongjmp(buf, 1);
    }
    else
    {
        // 从信号处理中跳转回来，或者从上面的主动跳转回来
        // 此时 sig_caught 可能已被信号处理置1，或保持0
    }

    // 释放内存
    free(g_memory);
    g_memory = NULL;
    restore_signal_handler();

    return sig_caught;
}

/**
 * 使用高精度计时器获取当前时间（纳秒）
 */
static inline long long current_time_ns()
{
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (long long)ts.tv_sec * 1000000000LL + ts.tv_nsec;
}

/**
 * 测试对齐与未对齐访问的性能差异
 * @return 未对齐/对齐的时间比率，若失败返回0
 */
static double test_performance_ratio()
{
    void *mem = malloc(2048); // 分配稍大内存，避免缓存影响
    if (!mem)
        return 0.0;

    // 对齐指针
    uint32_t *aligned = (uint32_t *)mem;
    // 未对齐指针（偏移1字节）
    uint32_t *unaligned = (uint32_t *)((char *)mem + 1);

    const int iterations = 5000000; // 增加迭代次数使差异更明显
    volatile uint32_t dummy = 0;    // 防止编译器优化

    // 测量对齐访问时间
    long long start = current_time_ns();
    for (int i = 0; i < iterations; i++)
    {
        *aligned = i;
        dummy += *aligned;
    }
    long long aligned_time = current_time_ns() - start;

    // 测量未对齐访问时间
    start = current_time_ns();
    for (int i = 0; i < iterations; i++)
    {
        *unaligned = i;
        dummy += *unaligned;
    }
    long long unaligned_time = current_time_ns() - start;

    free(mem);

    // 避免除零
    if (aligned_time == 0)
        return 0.0;
    return (double)unaligned_time / (double)aligned_time;
}

/**
 * 判断当前CPU架构是否严格对齐（如ARM）
 * 通过尝试执行一条未对齐访问并检查是否产生SIGBUS来判断
 * 此函数会覆盖之前的信号处理器，需单独调用
 */
static int is_strict_alignment_arch()
{
    return test_unaligned_signal();
}

/**
 * JNI入口：检测未对齐访问特征
 * 返回值：包含检测结果和原始数据的jobject (Map<String, Object>)
 */
JNIEXPORT jobject JNICALL
Java_com_emulator_detector_hardwarelayer_HardwareLayerDetector_detectUnalignedAccess(
    JNIEnv *env, jclass clazz)
{

    // 1. 测试是否触发SIGBUS
    int signal_triggered = test_unaligned_signal();

    // 2. 测试性能比率
    double perf_ratio = test_performance_ratio();

    // 3. 判断逻辑
    // 真实设备特征：
    //   - 在严格对齐架构（如ARM）上，应触发SIGBUS
    //   - 在允许未对齐的架构（如x86）上，不会触发，但性能比率通常较大（>2.0）
    // 模拟器特征：
    //   - 可能不会触发SIGBUS（即使模拟ARM，也可能允许未对齐）
    //   - 性能比率通常接近1.0（因为模拟器对未对齐访问处理开销小）

    // 先判断架构类型：通过是否触发信号来判断当前环境是否严格对齐
    // 注意：test_unaligned_signal() 已经执行了一次，我们可以用它的结果作为参考
    // 但为了准确，我们可以再调用一次独立测试，但没必要，因为刚刚的结果可用。

    int is_emulator = 0;
    if (signal_triggered)
    {
        // 当前环境触发SIGBUS → 应该是严格对齐架构
        // 真实设备上应该触发，模拟器可能不触发或触发但性能异常
        // 如果触发了，我们还需要检查性能比率：真实设备上未对齐访问通常极慢（>5倍）
        // 但这里我们简单认为触发即可，因为模拟器可能通过软件处理未对齐，但依然会触发信号？
        // 实际上模拟器可能不会触发SIGBUS，或者触发但处理较快。为了保险，结合性能比率。
        // 如果性能比率 < 1.5，可能模拟器（即便触发信号，但处理开销小）
        if (perf_ratio < 1.5)
        {
            is_emulator = 1; // 触发但性能比率低 → 模拟器特征
        }
        else
        {
            is_emulator = 0; // 触发且性能比率高 → 真实设备
        }
    }
    else
    {
        // 当前环境未触发SIGBUS → 可能是x86真实设备，或模拟器（x86或ARM模拟）
        // 此时依赖性能比率：真实x86上未对齐访问通常慢2-3倍；模拟器上可能接近1.0
        if (perf_ratio < 1.5)
        {
            is_emulator = 1; // 性能差异小 → 模拟器
        }
        else
        {
            is_emulator = 0; // 性能差异大 → 真实x86设备
        }
    }

    // 创建Map对象存储结果和原始数据
    jclass mapClass = (*env)->FindClass(env, "java/util/HashMap");
    if (mapClass == NULL)
    {
        return NULL;
    }

    jmethodID mapConstructor = (*env)->GetMethodID(env, mapClass, "<init>", "()V");
    if (mapConstructor == NULL)
    {
        return NULL;
    }

    jobject resultMap = (*env)->NewObject(env, mapClass, mapConstructor);
    if (resultMap == NULL)
    {
        return NULL;
    }

    jmethodID putMethod = (*env)->GetMethodID(env, mapClass, "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;");
    if (putMethod == NULL)
    {
        return NULL;
    }

    // 存储检测结果
    jclass booleanClass = (*env)->FindClass(env, "java/lang/Boolean");
    jmethodID booleanConstructor = (*env)->GetMethodID(env, booleanClass, "<init>", "(Z)V");
    jobject booleanValue = (*env)->NewObject(env, booleanClass, booleanConstructor, is_emulator);
    jstring resultKey = (*env)->NewStringUTF(env, "result");
    (*env)->CallObjectMethod(env, resultMap, putMethod, resultKey, booleanValue);

    // 创建数据Map
    jobject dataMap = (*env)->NewObject(env, mapClass, mapConstructor);

    // 存储原始数据
    jstring signalKey = (*env)->NewStringUTF(env, "signal_triggered");
    jobject signalValue = (*env)->NewObject(env, booleanClass, booleanConstructor, signal_triggered);
    (*env)->CallObjectMethod(env, dataMap, putMethod, signalKey, signalValue);

    jstring ratioKey = (*env)->NewStringUTF(env, "performance_ratio");
    jclass doubleClass = (*env)->FindClass(env, "java/lang/Double");
    jmethodID doubleConstructor = (*env)->GetMethodID(env, doubleClass, "<init>", "(D)V");
    jobject ratioValue = (*env)->NewObject(env, doubleClass, doubleConstructor, perf_ratio);
    (*env)->CallObjectMethod(env, dataMap, putMethod, ratioKey, ratioValue);

    // 存储架构类型
    jstring archKey = (*env)->NewStringUTF(env, "architecture_type");
    jstring archValue = (*env)->NewStringUTF(env, signal_triggered ? "strict_alignment" : "relaxed_alignment");
    (*env)->CallObjectMethod(env, dataMap, putMethod, archKey, archValue);

    // 存储判断依据
    jstring reasonKey = (*env)->NewStringUTF(env, "detection_reason");
    jstring reasonValue;
    if (signal_triggered)
    {
        if (perf_ratio < 1.5)
        {
            reasonValue = (*env)->NewStringUTF(env, "触发SIGBUS但性能比率低 (< 1.5)，可能是模拟器");
        }
        else
        {
            reasonValue = (*env)->NewStringUTF(env, "触发SIGBUS且性能比率高 (≥ 1.5)，可能是真实设备");
        }
    }
    else
    {
        if (perf_ratio < 1.5)
        {
            reasonValue = (*env)->NewStringUTF(env, "未触发SIGBUS且性能比率低 (< 1.5)，可能是模拟器");
        }
        else
        {
            reasonValue = (*env)->NewStringUTF(env, "未触发SIGBUS但性能比率高 (≥ 1.5)，可能是真实设备");
        }
    }
    (*env)->CallObjectMethod(env, dataMap, putMethod, reasonKey, reasonValue);

    // 将数据Map添加到结果Map
    jstring dataKey = (*env)->NewStringUTF(env, "data");
    (*env)->CallObjectMethod(env, resultMap, putMethod, dataKey, dataMap);

    return resultMap;
}