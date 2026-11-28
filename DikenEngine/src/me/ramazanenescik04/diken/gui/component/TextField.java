package me.ramazanenescik04.diken.gui.component;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.game.services.InputService;
import me.ramazanenescik04.diken.game.setting.EnumSettingType;
import me.ramazanenescik04.diken.game.setting.Setting;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.input.ClipboardAccess;
import me.ramazanenescik04.diken.input.KeyCode;
import me.ramazanenescik04.diken.gui.TextRenderer;
import me.ramazanenescik04.diken.gui.UDim2;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.ResourceLocator;

/**
 * TextField class for creating a text input field in the GUI.
 * This class extends the GuiCompoment class and provides functionality for rendering,
 * handling keyboard input, and managing focus state.
 * 
 * @author Ramazanenescik04
 */
public class TextField extends GuiComponent {
	
	public final Event OnTextChanged = new Event();
	public final Event OnPressedEnter = new Event();
	
	private String text = "";
	
	private int counter;
	private boolean isFocused;
	private boolean isPressingControl;
	private boolean isNumberField = false;

	public TextField() {
		this("", UDim2.zero, UDim2.defaultV);
	}

	public TextField(UDim2 position, UDim2 size) {
		this("", position, size);
	}
	
	public TextField(String text, UDim2 position, UDim2 size) {
		super("TextField", position, size);
		this.text = text;
	}

	public Bitmap render() {
		var width = this.getWidth();
		var height = this.getHeight();
		
		Bitmap bitmap = super.render();
		bitmap.fill(0, 0, width, height, 0xff484848);
		bitmap.box(0, 0, width - 1, height - 1, isFocused() ? 0xffffff00 : 0xffffffff);
		TextRenderer.render(getRenderedText(), bitmap, 2, 2);
		return bitmap;
	}
	
	protected String getRenderedText() {
		String text = new String(this.text);
		
		if(isFocused) {
			text = text + (this.counter / 6 % 12 > 6?"_":"");
		}
		return text;
	}
	
	public String getText() {
		return text;
	}
	
	public void setText(String text) {
		this.text = text;
		OnTextChanged.FireEvent(text);
	}
	
	public void setFocused(boolean focused) {
		this.isFocused = focused;
		InputService.setTextTypeMode(focused);
	}

	public boolean isFocused() {
		return isFocused;
	}

	public void tick(DikenEngine engine) {
		counter++;
		isPressingControl = engine.input.isKeyDown(KeyCode.CONTROL);
	}

	public void keyPressed(char character, int keyCode) {
		if (!isFocused) {
			return;
		}

		if (isPressingControl) {
			if (handleClipboardShortcut(keyCode)) {
				return;
			}
		}

		switch (keyCode) {
			case KeyCode.BACKSPACE -> removeLastCharacter();
			case KeyCode.ENTER -> confirmInput();
			case KeyCode.ESCAPE -> cancelInput();
			case KeyCode.DELETE -> clearText();
			default -> addCharacter(character);
		}
	}

	private boolean handleClipboardShortcut(int keyCode) {
		return switch (keyCode) {
			case KeyCode.V -> {
				pasteClipboard();
				yield true;
			}
			case KeyCode.C -> {
				copyClipboard();
				yield true;
			}
			default -> false;
		};
	}

	private void pasteClipboard() {
		try {
			String data = ClipboardAccess.readText();
			if (data != null) {
				text += data;
				notifyTextChanged();
			}

		} catch (Exception e) {
			DikenEngine.errorLog("Paste Clipboard Failed: ", e);
		}
	}

	private void copyClipboard() {
		try {
			ClipboardAccess.writeText(text);

		} catch (Exception e) {
			DikenEngine.errorLog("Copy Clipboard Failed: ", e);
		}
	}

	private void removeLastCharacter() {
		if (!text.isEmpty()) {
			text = text.substring(0, text.length() - 1);
			notifyTextChanged();
		}
	}

	private void clearText() {
		text = "";
		notifyTextChanged();
	}

	private void confirmInput() {
		isFocused = false;
		InputService.setTextTypeMode(false);

		this.OnPressedEnter.FireEvent();
	}

	private void cancelInput() {
		isFocused = false;
		InputService.setTextTypeMode(false);
	}

	private void addCharacter(char character) {
		if (isNumberField) {
			if (!Character.isDigit(character) 
					&& character != '.' 
					&& character != '-') {
				return;
			}
		} else {
			if (!DikenEngine.getEngine()
					.defaultFont
					.hasChar(character)) {
				return;
			}
		}

		text += character;
		notifyTextChanged();
	}

	private void notifyTextChanged() {
		OnTextChanged.FireEvent(text);
	}

	public void mouseClicked(int x, int y, int button, boolean isTouch) {
		if (button == 0) {
			if (isTouch) {
				this.isFocused = !this.isFocused;
				InputService.setTextTypeMode(this.isFocused);
			} else {
				this.isFocused = false;
				InputService.setTextTypeMode(false);
			}
		}
	}
	
	public TextField setNumberic() {
		this.isNumberField = true;
		return this;
	}
	
	private void setNumberic(boolean b) {
		this.isNumberField = b;
	}

	public boolean isNumberField() {
		return isNumberField;
	}

	public void setNumberField(boolean isNumberField) {
		this.isNumberField = isNumberField;
	}

	@Override
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey("textField", "TextField", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(3, 2));
		
		var settingCategory = SettingCategory
				.createSettingCategory(key)
				.addSetting(new Setting<Boolean>("Focused", this.isFocused, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setFocused))
				.addSetting(new Setting<Boolean>("Numberic", this.isNumberField, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setNumberic))
				.addSetting(new Setting<String>("Text", this.text, String.class, EnumSettingType.TEXT_FIELD).addChangeListener(this::setText));
		
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}

	@Override
	public void saveNodeData(DataOutputStream out) throws IOException {
		super.saveNodeData(out);
		out.writeUTF(text);
		out.writeInt(counter);
		out.writeBoolean(isFocused);
		out.writeBoolean(isNumberField);
	}

	@Override
	public void loadNodeData(DataInputStream in) throws IOException {
		super.loadNodeData(in);
		this.text = in.readUTF();
		this.counter = in.readInt();
		this.isFocused = in.readBoolean();
		this.isNumberField = in.readBoolean();
		this.isPressingControl = false;
	}
}
