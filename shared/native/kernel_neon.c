/* kernel.h built with -mfpu=neon; called only when /proc/cpuinfo says so. */
#define K(x) x##_neon
#include "kernel.h"
