# 为什么客户端要跑在 Xvfb :11

因为这台机器没有显示器，用户的 VNC 桌面 `:1` 不能碰（用户说的）。
所以 E-Loader 自己起 `Xvfb :11 -screen 0 1280x720x24 -ac +extension GLX +render -noreset`，并默认 `ELOADER_DISPLAY=:11`。
渲染用 Mesa 软件光栅（`LIBGL_ALWAYS_SOFTWARE=1`）。详见 [ADR-0017](决策记录/ADR-0017.md)、[验证记录.md](验证记录.md)、[常见问题.md](常见问题.md)。
