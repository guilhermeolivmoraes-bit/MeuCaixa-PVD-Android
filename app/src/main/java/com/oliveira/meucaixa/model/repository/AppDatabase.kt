package com.oliveira.meucaixa.model.repository

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.oliveira.meucaixa.model.dao.IngredientDao
import com.oliveira.meucaixa.model.dao.ProductDao
import com.oliveira.meucaixa.model.dao.ProductIngredientDao
import com.oliveira.meucaixa.model.dao.ReportsDao
import com.oliveira.meucaixa.model.dao.SaleDao
import com.oliveira.meucaixa.model.dao.UserDao
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.entity.SaleItem
import com.oliveira.meucaixa.model.entity.User

@Database(
    entities = [
        User::class,
        Product::class,
        Sale::class,
        SaleItem::class,
        Ingredient::class,
        ProductIngredient::class
    ],
    version = 12,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun ingredientDao(): IngredientDao
    abstract fun productIngredientDao(): ProductIngredientDao
    abstract fun reportsDao(): ReportsDao

    companion object {
        internal const val DATABASE_NAME = "meu_caixa_database"

        @Volatile
        private var instance: AppDatabase? = null

        @JvmField
        internal val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ingredients ADD COLUMN current_stock REAL NOT NULL DEFAULT 0.0")
            }
        }

        @JvmField
        internal val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sale_items ADD COLUMN costPrice REAL NOT NULL DEFAULT 0.0")
            }
        }

        @JvmField
        internal val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // PRODUCTS: price and costPrice to TEXT
                db.execSQL("CREATE TABLE IF NOT EXISTS `products_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `product_name` TEXT, `product_price` TEXT, `product_stock` REAL NOT NULL, `unit_type` TEXT, `is_own_production` INTEGER NOT NULL, `cost_price` TEXT, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("INSERT INTO `products_new` (`id`, `user_id`, `product_name`, `product_price`, `product_stock`, `unit_type`, `is_own_production`, `cost_price`) SELECT `id`, `user_id`, `product_name`, CAST(`product_price` AS TEXT), `product_stock`, `unit_type`, `is_own_production`, CAST(`cost_price` AS TEXT) FROM `products`")
                db.execSQL("DROP TABLE `products`")
                db.execSQL("ALTER TABLE `products_new` RENAME TO `products`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_user_id` ON `products` (`user_id`)")

                // SALES: totalPrice and totalCost to TEXT
                db.execSQL("CREATE TABLE IF NOT EXISTS `sales_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `date` INTEGER NOT NULL, `totalPrice` TEXT, `totalCost` TEXT, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("INSERT INTO `sales_new` (`id`, `user_id`, `date`, `totalPrice`, `totalCost`) SELECT `id`, `user_id`, `date`, CAST(`totalPrice` AS TEXT), CAST(`totalCost` AS TEXT) FROM `sales`")
                db.execSQL("DROP TABLE `sales`")
                db.execSQL("ALTER TABLE `sales_new` RENAME TO `sales`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_user_id` ON `sales` (`user_id`)")

                // SALE_ITEMS: productPrice and costPrice to TEXT
                db.execSQL("CREATE TABLE IF NOT EXISTS `sale_items_new` (`saleId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, `productName` TEXT, `productPrice` TEXT, `costPrice` TEXT, `quantity` REAL NOT NULL, PRIMARY KEY(`saleId`, `productId`), FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
                db.execSQL("INSERT INTO `sale_items_new` (`saleId`, `productId`, `productName`, `productPrice`, `costPrice`, `quantity`) SELECT `saleId`, `productId`, `productName`, CAST(`productPrice` AS TEXT), CAST(`costPrice` AS TEXT), `quantity` FROM `sale_items`")
                db.execSQL("DROP TABLE `sale_items`")
                db.execSQL("ALTER TABLE `sale_items_new` RENAME TO `sale_items`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_saleId` ON `sale_items` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_productId` ON `sale_items` (`productId`)")

                // INGREDIENTS: packagePrice to TEXT
                db.execSQL("CREATE TABLE IF NOT EXISTS `ingredients_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `name` TEXT, `packagePrice` TEXT, `packageQuantity` REAL NOT NULL, `unitOfMeasure` TEXT, `current_stock` REAL NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("INSERT INTO `ingredients_new` (`id`, `user_id`, `name`, `packagePrice`, `packageQuantity`, `unitOfMeasure`, `current_stock`) SELECT `id`, `user_id`, `name`, CAST(`packagePrice` AS TEXT), `packageQuantity`, `unitOfMeasure`, `current_stock` FROM `ingredients`")
                db.execSQL("DROP TABLE `ingredients`")
                db.execSQL("ALTER TABLE `ingredients_new` RENAME TO `ingredients`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ingredients_user_id` ON `ingredients` (`user_id`)")
            }
        }

        @JvmStatic
        fun getDatabase(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: buildDatabase(context).also { instance = it }
            }

        // RNF03: sem fallback destrutivo. Mudança de schema exige Migration explícita;
        // bancos anteriores à versão 9 não têm caminho de migração e falham ao abrir.
        private fun buildDatabase(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DATABASE_NAME)
                .addMigrations(MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
                .build()
    }
}
