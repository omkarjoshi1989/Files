inside MainActivity generate list of calendar events from Supabase to UI as follows,
1. first and formost when activity is launched dont go ahead without logging in. Use all available google logged in email ids on device to allow user to login
2. whichever email is user will select only show calendar entries for that user as per column 'owner'
3. please mind the date format on table which is yyyy-mm-dd . But inside app SHOW DATE FORMAT AS dd-mm-yyyy
4. while displaying entries on UI, forget original year from calendar entry. and consider and display events from 1st January to 31st december. Also make sure to display upcoming dd-mm event to show on top and most recent past event must be shown at the bottom , since we are not considering original years values while showing events in list
5. As future implementation, I will provide screenshot of how each row must look like. Also i will share screenshot for how each event long press should display alert dialog UI to user