package cn.academy.ability;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Manages all registered ability categories.
 *
 * Port notes:
 * - Original used LambdaLib2's registry system via @RegistryMod.
 * - Now uses a simple singleton with explicit register() calls.
 * - finalizeRegistration() must be called during mod init AFTER all categories register.
 */
public class CategoryManager {

    public static final CategoryManager INSTANCE = new CategoryManager();

    private final List<Category> categories = new ArrayList<>();
    private boolean finalized = false;

    private CategoryManager() {}

    /**
     * Register a category. Must be called before finalizeRegistration().
     */
    public void register(Category category) {
        if (finalized)
            throw new IllegalStateException("Cannot register categories after finalization");
        if (getCategory(category.getName()) != null)
            throw new IllegalArgumentException("Duplicate category: " + category.getName());
        category.catID = categories.size();
        categories.add(category);
    }

    /**
     * Lock the registry. Called by AcademyCraft.onInitialize() after all mods have registered.
     */
    public void finalizeRegistration() {
        finalized = true;
    }

    public Category getCategory(int id) {
        if (id < 0 || id >= categories.size())
            return null;
        return categories.get(id);
    }

    public Category getCategory(String name) {
        for (Category c : categories)
            if (c.getName().equals(name))
                return c;
        return null;
    }

    public List<Category> getCategories() {
        return Collections.unmodifiableList(categories);
    }

    public int getCategoryCount() {
        return categories.size();
    }
}
