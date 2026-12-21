# 为什么不用 Gradle

因为 Gradle 在本机起不来。
```
FAILURE: Build failed with an exception.
* What went wrong:
Gradle could not start your build.
> Could not initialize native services.
   > Failed to load native library 'libnative-platform.so' for Linux amd64.
```
于是改成了 javac + bash。详见 [ADR-0002](决策记录/ADR-0002.md)、[为什么没有语法糖.md](为什么没有语法糖.md)、[代码规范.md](代码规范.md)。
