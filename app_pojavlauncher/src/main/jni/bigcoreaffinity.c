//
// Created by maks on 19.06.2023.
//

#define _GNU_SOURCE // we are GNU GPLv3

#include "bigcoreaffinity.h"
#include <linux/limits.h>
#include <stdbool.h>
#include <unistd.h>
#include <stdio.h>
#include <fcntl.h>
#include <stdlib.h>
#include <sched.h>
#include <string.h>
#include <errno.h>
#include <pthread.h>

#define FREQ_MAX 256

static cpu_set_t bigcore_affinity_set;
static bool big_core_set_ready = false;
static _Thread_local bool big_core_affine = false;
static pthread_mutex_t bigcore_affinity_mutex = PTHREAD_MUTEX_INITIALIZER;

void bigcore_format_cpu_path(char* buffer, unsigned int cpu_core) {
    snprintf(buffer, PATH_MAX, "/sys/devices/system/cpu/cpu%i/cpufreq/cpuinfo_max_freq", cpu_core);
}

static void compute_big_core_set(void) {
    char path_buffer[PATH_MAX];
    char freq_buffer[FREQ_MAX];
    char* discard;
    unsigned long core_freq;
    unsigned long max_freq = 0;
    unsigned int corecnt = 0;
    unsigned int big_core_id = 0;
    while(1) {
        bigcore_format_cpu_path(path_buffer, corecnt);
        int corefreqfd = open(path_buffer, O_RDONLY);
        if(corefreqfd != -1) {
            ssize_t read_count = read(corefreqfd, freq_buffer, FREQ_MAX - 1);
            close(corefreqfd);
            if(read_count > 0) {
                freq_buffer[read_count] = 0;
                core_freq = strtoul(freq_buffer, &discard, 10);
                if(core_freq >= max_freq) {
                    max_freq = core_freq;
                    big_core_id = corecnt;
                }
            }
        }else{
            break;
        }
        corecnt++;
    }
    printf("bigcore: big CPU number is %u, frequency %lu Hz\n", big_core_id, max_freq);
    CPU_ZERO(&bigcore_affinity_set);
    if(big_core_id < CPU_SETSIZE) {
        CPU_SET(big_core_id, &bigcore_affinity_set);
    }
    big_core_set_ready = true;
}

void make_big_core_affine(void) {
    if(big_core_affine) return;
    if(!big_core_set_ready) {
        pthread_mutex_lock(&bigcore_affinity_mutex);
        if(!big_core_set_ready) {
            compute_big_core_set();
        }
        pthread_mutex_unlock(&bigcore_affinity_mutex);
    }
    int result = sched_setaffinity(0, sizeof(cpu_set_t), &bigcore_affinity_set);
    if(result != 0) {
        printf("bigcore: setting affinity failed: %s\n", strerror(errno));
    }else{
        printf("bigcore: forced current thread onto big core\n");
        big_core_affine = true;
    }
}

void bigcore_set_affinity(void) {
    make_big_core_affine();
}