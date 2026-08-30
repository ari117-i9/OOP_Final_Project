# Project Reflection


## OOP applied


Inheritance is used in Beneficiary which is a sealed abstract class extended by Individual and Family. Both subclasses share beneficiaryId, name, address, and phoneNo from the parent, but each implements headCount differently where Individual always returns 1, while Family sums noAdults and noChildren. The distribution planner and the beneficiaries table calls headCount and description on a plain Beneficiary reference without caring which subtype it actually holds, which applies subtype polymorphism so the implementation runs based on the object's real type and not the reference type. Parametric polymorphism is used in the persistence layer. Repository[T, A] is generic for the entity type and its ID type, and it's implemented once per entity for items, beneficiaries, requests, and distribution orders such as ItemRepository extends Repository[Item, String]. The generic method findMatching(predicate: T => Boolean): List[T] is written once in the trait and reused by ItemRepository and RequestRepository like Item.isExpiringWithin is passed straight into findMatching. Immutability is clearly applied in Item where receiveStock and issueStock don't mutate an item's quantity in place, they construct and return a new Item with the updated value. unitCostCents is also private[model], so only code inside model can see the raw cents value and everything else goes through the derived unitCost/totalValue which keeps money math consistent and stops controllers from touching a representation detail they shouldn't need.


## Problems


The main problems that I encountered were bugs that surfaced late in development. For example, there was stale lookups on the Requests tab after adding new items or beneficiaries so if a user tried to create a request it would show empty beneficiary and item lists but the data was in the database and would refresh by restarting the app, but the Requests tab had loaded its ComboBox/ListView contents once at startup and never refreshed them. The fix was to add a refreshLookups() method to RequestsController and DistributionOrdersController, which had the same issue that re-queries beneficiaries and items, then wire MainController to call refreshLookups() whenever the tab pane's selected tab changes to Requests or Distribution Orders.


## Strengths & Weaknesses


One strength of the design is how well it fits a single coordinator working alone which is the enum-driven forms (category, location, temperature, urgency) to keep data entry consistent without a separate admin screen for managing lookup values, and the distribution planner turns the allocation problem to split limited stock across competing requests by urgency and household size into a single button press. Weaknesses include, class Request stores requestedItemCodes as a plain list but exposes no methods to work with it, so callers reach in directly instead of asking the object. DistributionPlanner and RequestsController each independently write requestedItemCodes.contains(item.itemCode) to check whether a request includes an item so the same query duplicated in two unrelated classes rather than defined once as a method like Request.includesItem.




