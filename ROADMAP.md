# Roadmap for Final Submission

**Name:** Arafat Haque Biswas  
**Student ID:** 24241325  
**Course:** CSE489 – Mobile App Development  
**Project:** SafeStitch

For my 50% submission, I focused on the basic features of my project. Some advanced features have already been developed in the full project, but they still need improvements and proper testing.

My plan for the final submission is to complete the remaining features, fix the existing problems and make the application more stable and easier to use.

## 1. Safety inspection and hazard management

- Add corrective actions when equipment fails an inspection.
- Assign safety problems to a responsible person with a priority and deadline.
- Allow users to upload photos after fixing a reported problem.
- Allow admins to verify whether a problem has been fixed properly.
- Improve photo-based inspections and inspection history.
- Add filtering options to find previous inspection records easily.

## 2. PDF reports and QR codes

- Generate PDF reports for completed inspections.
- Add company names, logos and other necessary information to the reports.
- Allow users to download and share inspection reports.
- Generate printable QR code sheets for registered equipment.

The QR scanning feature is currently working, but I want to improve the related features and test them more before the final submission.

## 3. Admin features

- Allow admins to add, edit and remove inspection checklist questions.
- Add options to import and export checklists.
- Improve database management.
- Add a read-only database viewer for admins.
- Add optional online synchronization without affecting the offline functionality.

## 4. Navigation and live location

This is one of the most challenging parts of my project. I have already spent a lot of time trying to make these features work properly.

My remaining plans are:

- Show walking routes between different rooms.
- Show emergency routes to the nearest fire exit or assembly point.
- Improve live location and indoor positioning.
- Use phone sensors and step counting to improve location accuracy.
- Improve floor plan alignment, direction and distance calculation.

The live location feature is still not working as I expected. I need to spend more time on this part before my final submission.

## 5. Floor plan management

- Improve the floor plan editor.
- Allow users to import floor plans from PDF files or images.
- Add options to create and edit corridors.
- Allow administrators to request changes before approving a floor plan.
- Allow normal users to submit suggestions.
- Maintain the history of floor plan submissions, changes and approvals.
- Allow administrators to download original floor plans.

## 6. Equipment and incident management

- Add more detailed equipment inspections.
- Add equipment manuals and safety instructions.
- Assign repair work to a responsible person.
- Set deadlines for reported problems.
- Allow users to save incident report references as PDF files.
- Improve the staff dashboard.
- Show pending problems, overdue repairs and equipment expiry dates.
- Add search options for previous incidents and inspections.

## 7. Offline functionality and server connection

I faced several problems with offline functionality during development. Some features worked properly, while others still needed a server connection.

For the final submission, I want to:

- Improve offline functionality as much as possible.
- Make sure locally saved data is not lost.
- Improve the connection between the application and the backend.
- Deploy the backend on a server using HTTPS.
- Allow users to access server-dependent features without connecting their phones to my MacBook.

## 8. Application integration and final release

- Complete the integration of the existing functional modules into one application.
- Provide one installable APK.
- Improve the overall user interface.
- Test all user roles and their permissions.
- Test the application on physical Android devices.
- Prepare a signed release APK.
- Prepare for Google Play internal testing.

## 9. Problems already fixed

During development, I found a problem where one user could continue an unfinished inspection that belonged to another user.

This problem has been fixed in the current milestone. Now users can only continue their own unfinished inspections. They can view another user's inspection from the history when permitted, but they cannot edit that user's unfinished inspection.

Tests were also added to check whether this functionality works correctly. The same fix still needs to be applied to the full project.

## Final goal

My main goal is to complete a functional safety management application that can be used in industrial and institutional environments.

There are still some problems with live location, navigation and offline functionality. I hope to solve these problems before the final submission and make the application more reliable through further development and testing.
