package cn.academy.ability;

import cn.lambdalib2.util.Debug;
import com.google.common.collect.ImmutableList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Handler of all category instances. You must register all the categories here.
 * @author WeAthFolD
 */
public class CategoryManager {

    public static CategoryManager INSTANCE = new CategoryManager();

    /** FMLPostInitializationEvent callback of the original. */
    public static void postInit() {
        INSTANCE.bake();
    }

    private final List<Category> catList = new ArrayList<>();

    private boolean _baked = false;

    private CategoryManager() {}

    public void register(Category cat) {
        Debug.require(!_baked, "CategoryManager.registry() can only be called before postInit");
        catList.add(cat);
    }

    public Category getCategory(int id) {
        return catList.get(id);
    }

    public List<Category> getCategories() {
        return ImmutableList.copyOf(catList);
    }

    public int getCategoryCount() {
        return catList.size();
    }

    public Category getCategory(String name) {
        for (Category c : catList) {
            if (c.getName().equals(name))
                return c;
        }
        return null;
    }

    private void bake() {
        _baked = true;
        // Original: sorted by name. The ids are saved (AbilityData#catID, induction factor metadata): the categories
        // added by the port come after the original ones so that the original ids stay the same, in their order of
        // addition (Category#addedOrder) so that a new one never shifts an earlier one.
        catList.sort(Comparator.comparing((Category c) -> c.addedContent).thenComparingInt((Category c) -> c.addedOrder)
                .thenComparing(Category::getName));
        for (int idx = 0; idx < catList.size(); ++idx) {
            catList.get(idx).catID = idx;
        }
    }

}
