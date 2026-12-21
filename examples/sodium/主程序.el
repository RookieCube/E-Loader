' Sodium 简易移植（ELoader 原生版，最小可验证版）：
' 性能模式（F8 开关）：跳过界面背景渲染（TitleScreen / Screen 的 extractBackground、extractBlurredBackground、extractPanorama）
' F9：停止客户端（冒烟测试用）
.版本 2
.支持库 ELoader
.程序集 Sodium简易移植
.程序集变量 性能模式, 逻辑型
.程序集变量 已经打印过跳过, 逻辑型

.子程序 入口, , 公开
输出日志 (“[Sodium简易] 入口：注册性能模式开关与背景渲染钩子”)
置注册表项 (“信息”, “sodium”, “已加载”)
注册按键绑定 (“切换性能模式”, 297, “切换性能模式”)
注册按键绑定 (“退出测试”, 298, “退出测试”)
置钩子方法头 (“net.minecraft.client.gui.screens.TitleScreen”, “extractBackground”, “跳过背景”)
置钩子方法头 (“net.minecraft.client.gui.screens.Screen”, “extractBackground”, “跳过背景”)
置钩子方法头 (“net.minecraft.client.gui.screens.Screen”, “extractBlurredBackground”, “跳过背景”)
置钩子方法头 (“net.minecraft.client.gui.screens.Screen”, “extractPanorama”, “跳过背景”)

.子程序 切换性能模式
.如果 (性能模式 ＝ 假)
    性能模式 ＝ 真
    输出日志 (“[Sodium简易] 性能模式 = 开（跳过界面背景渲染）”)
.否则
    性能模式 ＝ 假
    输出日志 (“[Sodium简易] 性能模式 = 关（恢复界面背景渲染）”)
.如果结束

.子程序 退出测试
输出日志 (“[Sodium简易] 退出测试，停客户端”)
停客户端 ()

.子程序 跳过背景
.如果真 (性能模式 ＝ 真)
    取消调用 ()
    .如果真 (已经打印过跳过 ＝ 假)
        已经打印过跳过 ＝ 真
        输出日志 (“[Sodium简易] 已跳过界面背景渲染：位置 = ” ＋ 取钩子位置 () ＋ “，宿主 = ” ＋ 到文本 (取钩子宿主对象 ()))
    .如果真结束
.如果真结束
