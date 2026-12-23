package com.ggscale.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.util.SelectionManager;

/**
 * 访问告示牌编辑界面的内部状态，用于在其左侧注入「注入标签名称」按钮。
 */
@Mixin(AbstractSignEditScreen.class)
public interface AbstractSignEditScreenAccessor {
	@Accessor("blockEntity")
	SignBlockEntity getSignBlockEntity();

	@Accessor("front")
	boolean isFront();

	@Accessor("messages")
	String[] getMessages();

	@Accessor("currentRow")
	int getCurrentRow();

	@Accessor("currentRow")
	void setCurrentRow(int row);

	@Accessor("selectionManager")
	SelectionManager getSelectionManager();

	/** 对应 AbstractSignEditScreen#setCurrentRowMessage(String)：更新当前行文本、SignText 与方块实体。 */
	@Invoker("setCurrentRowMessage")
	void invokeSetCurrentRowMessage(String message);
}
