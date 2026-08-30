# Development Log

-------

## Log 1 - 03/08/2026

- Create project 
- Upload UML class diagram
- Update project directory to follow UML diagram and assignment submission structure
- Update sbt build
- Update submission_manifest
- Update README
--------
## Log 2 - 04/08/2026

- Update sbt build 
- create enum types (Category, MeasurementUnit, Location, Temperature, Urgency)
- create and implement DatabaseInitializer
- create and implement IdGenerator
- create and implement attributes and behaviors of Beneficiary, Individual, Family, Item, Request, AllocatedItem and DistributionOrder
- Update AI log
--------
## Log 3 - 05/08/2026

- create and implement generic trait Repository
- create and implement ItemRepository 
- Update AI log
-------
## Log 4 - 06/08/2026

- Create BeneficiaryRepository, DistributionOrderRepository and RequestRepository and implement methods findAll, findById, save and delete
- Update AI log

-------
## Log 5 - 07/08/2026
- Implement parametric function search in generic trait Repository
- Update ItemRepository, BeneficiaryRepository, DistributionOrderRepository and RequestRepository to implement search function
- Created and implemented view tabs and controllers for inventory, beneficiaries and application shell.
- Perform bug fixes in BeneficiaryRepository, Beneficiary

-------
## Log 6 - 08/08/2026
- Created and implemented DistributionPlanner that is the algorithm to generate distribution orders.
- Created and implemented view tabs and controllers for distribution orders and requests.
- Update main shell to link the 4 views.

-------
## Log 7 - 09/08/2026
- Fix database bug: implement cascading delete when a user tries to delete an Item, Beneficiary or Request so there is no FK conflict.
- Fix data disparity bug between controllers: whenever user switches to requests or distribution orders tab, the controllers will refresh the reference data they have of the items and beneficiaries in the database.

------
## Log 8 - 10/08/2026
- Implement keywords using and given to contextually access the DBSession in a database transaction block in ItemRepository, BeneficiaryRepository, RequestRepository and DistributionOrderRepository to follow Scala 3 convention instead of keyword implicit (Scala 2).
- Change implementation of controllers to collect errors using only immutable collections instead of ListBuffer.
