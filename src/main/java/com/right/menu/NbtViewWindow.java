package com.right.menu;

import com.right.menu.logic.NbtWindowLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * NBT 查看窗口（纯客户端、只读）：点击「属性」后本地打开，展示当前客户端槽位 ItemStack 的
 * 格式化 NBT 文本。不发送任何网络包、不改服务端物品、不调用 getOrCreateTag()。
 *
 * <p>布局坐标全部以窗口左上角 {@code (x, y)} 为基准计算，随拖动整体偏移；渲染与命中检测
 * 复用同一套 GUI 坐标（布局/滚动纯逻辑见 {@link NbtWindowLayout#layout(int, int)}）。
 *
 * <p>命中优先级：右上角贴边扁平 X → 右下角确定 → 滚动条（上下箭头 + 滑块拖动）→ 顶部边缘拖动；
 * 点击窗口内其它空白吞掉不穿透，点击窗口外关闭整个窗口与右键菜单。
 */
@OnlyIn(Dist.CLIENT)
public final class NbtViewWindow extends NbtWindowLayout {

    /** 窗口打开时的槽位 ItemStack 快照（只读）。 */
    public ItemStack stack;
    /** 已按文本页宽度折行后的显示行（打开时一次性缓存，滚动/箭头/拖动只改 scrollOffset 不重算）。 */
    public List<FormattedCharSequence> lines = new ArrayList<>();
    /** 空状态（无 NBT 或空 CompoundTag）：正文居中显示「无 NBT 标签」，不显示滚动条/箭头。 */
    public boolean empty;

    public boolean draggingWindow;
    public int dragOffX, dragOffY;

    /** 滚动条拖动中标志。 */
    public boolean draggingScrollbar;

    @Override
    public int totalLines() {
        return lines.size();
    }

    /**
     * 读取快照 ItemStack 的只读 NBT 并格式化为折行文本行。
     * 无 NBT 或空 CompoundTag 统一显示「无 NBT 标签」；优先使用 1.20.1 原版
     * {@link NbtUtils#toPrettyComponent} 的 pretty 输出，再按文本页宽度折行。
     * 仅在打开时调用一次，之后滚动/箭头/拖动只更新 scrollOffset。
     */
    public void computeLines(Font font) {
        CompoundTag tag = stack == null ? null : stack.getTag();
        if (tag == null || tag.isEmpty()) {
            empty = true;
            lines = new ArrayList<>();
            lines.add(RightMenuFonts.smileySans("无 NBT 标签").getVisualOrderText());
            return;
        }
        empty = false;
        String pretty = NbtUtils.toPrettyComponent(tag).getString();
        List<FormattedCharSequence> out = new ArrayList<>();
        for (String raw : pretty.split("\n", -1)) {
            if (raw.isEmpty()) {
                out.add(FormattedCharSequence.EMPTY);
                continue;
            }
            // 用得意黑字体的 Component 折行，宽度按该字体测量，避免与默认字体宽度不一致
            out.addAll(font.split(RightMenuFonts.smileySans(raw), textW));
        }
        lines = out;
    }
}
