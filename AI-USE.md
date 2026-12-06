Use of AI Tools

Name: Arafat Haque Biswas
Student ID: 24241325
Course: CSE489 – Mobile App Development
Project: SafeStitch
Submission: 50% Project Milestone

How I used AI

The project idea, research, feature selection and requirements came from my own ideas and understanding. I mainly used Claude Code to help me with coding, debugging and implementing the features. I also received some assistance from ChatGPT with prompts and documentation.

I explained my requirements to Claude and gave instructions according to what I wanted to implement in my project.

Problems I faced

During the development of my project, I faced many problems. It was not possible to solve everything with a single prompt. Sometimes I had to give four or five prompts for the same problem, but it still did not work properly.

Some of the problems I faced were:

Offline functionality was not working properly.

Live location was not showing the correct position.

Indoor navigation and location tracking were not working as expected.

QR scanning was working, but some related features needed improvement.

Sometimes fixing one problem created another problem.

Sometimes Claude reached its usage limit before solving the problem.

Examples of my prompts and follow-up instructions

The following are reconstructed examples of how I communicated with Claude during development. They explain the problems I faced and how I requested changes, rather than being exact copies of my original conversations.

1. Offline functionality

My main requirement was that the basic safety features should work without an internet connection.

Prompt 1:
Make the application work offline so that users can access equipment information and save inspection reports without an internet connection.

The first solution did not work properly.

Prompt 2:
The offline functionality is still not working. When I disconnect the internet, some information is not available. Check how the application stores data and make sure equipment details and inspection records are saved locally.

Prompt 3:
I checked again, but the problem is still there. Check the local database and make sure the application is not making unnecessary server requests for offline features.

Prompt 4:
Test the application in airplane mode. Try opening equipment details, scanning QR codes and saving an inspection. Check whether the saved data is still available after closing and reopening the application.

The offline functionality improved, but some server-dependent features still need further work.

2. Live location and indoor positioning

This was one of the most difficult features for me to implement.

Prompt 1:
Add live location to the floor plan so that users can see their current position inside the building.

The location was not showing correctly.

Prompt 2:
The location is not accurate. Check the location permissions and GPS accuracy. Make sure the current position is displayed correctly on the floor plan.

Prompt 3:
It is still not working properly. GPS may not be accurate inside a building. Try using phone sensors and step counting to improve indoor positioning.

Prompt 4:
The position still does not match the actual location. Check the floor plan scale, direction, movement calculation and location updates.

Prompt 5:
The live location problem is still not fixed. Check the implementation again and identify which parts are causing the incorrect position. Do not change the other working features.

Even after several attempts, the live location feature did not work as I expected. Sometimes Claude reached its usage limit while I was trying to solve this problem. I plan to continue working on it before my final submission.

3. QR code and barcode scanning

I wanted users to scan equipment QR codes and barcodes instead of entering equipment information manually.

Prompt 1:
Add QR code and barcode scanning so that users can identify equipment using the phone camera.

Prompt 2:
The QR scanning is working, but check whether the scanned code opens the correct equipment information from the database.

Prompt 3:
Make sure users can scan equipment codes without an internet connection. If the camera cannot read the code, allow the user to enter it manually.

Prompt 4:
Test both QR codes and barcodes with registered equipment. Also check what happens when a user scans an equipment code that is not registered.

The basic QR and barcode scanning functionality is working now. However, I want to test it with more equipment before the final submission.

4. Inspection and user permissions

Different users have different responsibilities in my project. I wanted to make sure that each user could only access the features allowed for their role.

Prompt 1:
Create different user roles and give each role access according to its responsibilities.

Prompt 2:
Check the permissions again. An employee should be able to report a hazard but should not be able to perform equipment inspections.

Prompt 3:
There is a problem with unfinished inspections. When another user logs in and opens the same equipment, they can continue an inspection started by a different user. Fix this problem.

Prompt 4:
Make sure every unfinished inspection belongs to the correct user. Another user should not be able to edit it. Test this with different accounts.

The unfinished inspection problem has now been fixed in the current milestone.

5. Emergency navigation

I wanted users to find the nearest fire exit during an emergency.

Prompt 1:
Add a feature that shows the shortest route to the nearest fire exit.

Prompt 2:
The route should follow the actual corridors on the floor plan. It should not go through walls or restricted areas.

Prompt 3:
The route is still not correct in some cases. Check how the starting position connects to the nearest corridor.

Prompt 4:
Test emergency routes from different locations and make sure the destination is reachable through the corridors.

This feature still needs improvement and proper testing, especially because the live location functionality is not accurate enough.

Difficulties while using AI

One of the biggest problems I faced was that Claude sometimes reported that a problem was fixed, but when I tested the application, the problem was still there.

I had to explain the same problem again with more details. Sometimes I had to give four or five prompts just to fix one feature. There were also situations where Claude reached its usage limit before completing the task.

Because of these problems, I could not complete all the features as I originally planned for the current submission.

Current progress

For my 50% submission, I focused on completing the basic functionalities of my project. I tested the features on an Android emulator, but some functionalities still need improvement.

The live location and some offline functionalities are still not working exactly as I expected, even after giving several prompts to Claude.

The basic QR scanning, equipment registration, safety inspections and hazard reporting features are working in the current milestone, based on the testing completed so far.

I hope the basic functionalities of my 50% submission will work properly. Before my final submission, I will try to solve the remaining problems, complete the advanced features and finish the integration of the existing modules into one application.

My contribution

The project concept, research, requirements and feature selection were based on my own ideas. I used Claude as a coding assistant to implement them.

Throughout the development process, I provided instructions, checked the results, identified problems and requested changes. I also decided which features should be included in the 50% submission and which features should be completed later.
