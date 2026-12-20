package zaia.pipboy;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** the JEI side of the recipe browser: every item JEI lists and every recipe category JEI knows, drawn by JEI itself */
final class JeiBridge {
    static volatile IJeiRuntime rt;

    static List<ItemStack> items() {
        IJeiRuntime r = rt;
        if (r == null) return List.of();
        return new ArrayList<>(r.getIngredientManager().getAllIngredients(VanillaTypes.ITEM_STACK));
    }

    private static IFocus<ItemStack> focus(IJeiRuntime r, ItemStack s, boolean uses) {
        return r.getJeiHelpers().getFocusFactory().createFocus(uses ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, s);
    }

    static List<Object> layouts(ItemStack s, boolean uses, int max) {
        IJeiRuntime r = rt;
        List<Object> out = new ArrayList<>();
        if (r == null) return out;
        var rm = r.getRecipeManager();
        IFocus<ItemStack> f = focus(r, s, uses);
        IFocusGroup fg = r.getJeiHelpers().getFocusFactory().createFocusGroup(List.of(f));
        for (IRecipeCategory<?> c : rm.createRecipeCategoryLookup().limitFocus(List.of(f)).get().toList()) {
            add(r, c, f, fg, out, max);
            if (out.size() >= max) break;
        }
        return out;
    }

    private static <T> void add(IJeiRuntime r, IRecipeCategory<T> c, IFocus<ItemStack> f, IFocusGroup fg, List<Object> out, int max) {
        var rm = r.getRecipeManager();
        for (T rec : rm.createRecipeLookup(c.getRecipeType()).limitFocus(List.of(f)).get().toList()) {
            try { rm.createRecipeLayoutDrawable(c, rec, fg).ifPresent(out::add); } catch (Throwable ignored) { }
            if (out.size() >= max) return;
        }
    }

    static int count(ItemStack s, boolean uses) {
        IJeiRuntime r = rt;
        if (r == null) return 0;
        var rm = r.getRecipeManager();
        IFocus<ItemStack> f = focus(r, s, uses);
        int n = 0;
        for (IRecipeCategory<?> c : rm.createRecipeCategoryLookup().limitFocus(List.of(f)).get().toList())
            n += (int) rm.createRecipeLookup(c.getRecipeType()).limitFocus(List.of(f)).get().count();
        return n;
    }

    private static Rect2i rect(Object l) { return ((IRecipeLayoutDrawable<?>) l).getRect(); }
    /** size including JEI's own border around the recipe */
    static int w(Object l) { return ((IRecipeLayoutDrawable<?>) l).getRectWithBorder().getWidth(); }
    static int h(Object l) { return ((IRecipeLayoutDrawable<?>) l).getRectWithBorder().getHeight(); }
    /** how far the border reaches left of / above the recipe position */
    static int padX(Object l) { var d = (IRecipeLayoutDrawable<?>) l; return d.getRect().getX() - d.getRectWithBorder().getX(); }
    static int padY(Object l) { var d = (IRecipeLayoutDrawable<?>) l; return d.getRect().getY() - d.getRectWithBorder().getY(); }
    static String title(Object l) { return ((IRecipeLayoutDrawable<?>) l).getRecipeCategory().getTitle().getString(); }

    static void draw(Object l, GuiGraphics g, int x, int y, int mx, int my) {
        var d = (IRecipeLayoutDrawable<?>) l;
        d.setPosition(x, y);
        d.drawRecipe(g, mx, my);
    }
    static void overlays(Object l, GuiGraphics g, int mx, int my) { ((IRecipeLayoutDrawable<?>) l).drawOverlays(g, mx, my); }

    static ItemStack under(Object l, int mx, int my) {
        var d = (IRecipeLayoutDrawable<?>) l;
        return d.getRecipeSlotUnderMouse(mx, my).flatMap(sl -> sl.getDisplayedIngredient(VanillaTypes.ITEM_STACK)).orElse(ItemStack.EMPTY);
    }

    private JeiBridge() { }
}
