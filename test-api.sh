#!/bin/bash

echo "=== CREMAS API Test Script ==="
echo ""

# Colors
GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m' # No Color

API_URL="http://localhost:8080/api"

echo "1. Testing Admin Setup..."
response=$(curl -s -X POST $API_URL/auth/setup-admin)
echo "Response: $response"
if echo "$response" | grep -q "success.*true"; then
    echo -e "${GREEN}✓ Admin created successfully${NC}"
else
    echo -e "${RED}✗ Failed to create admin${NC}"
fi
echo ""

echo "2. Verifying Admin..."
response=$(curl -s $API_URL/auth/verify-admin)
echo "Response: $response"
if echo "$response" | grep -q "passwordMatchesAdmin123.*true"; then
    echo -e "${GREEN}✓ Admin password verified${NC}"
else
    echo -e "${RED}✗ Admin password verification failed${NC}"
fi
echo ""

echo "3. Testing Login..."
response=$(curl -s -X POST $API_URL/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}')
echo "Response: $response"
if echo "$response" | grep -q "success.*true"; then
    echo -e "${GREEN}✓ Login successful${NC}"
else
    echo -e "${RED}✗ Login failed${NC}"
fi
echo ""

echo "4. Adding Classroom..."
response=$(curl -s -X POST $API_URL/admin/classrooms \
  -H "Content-Type: application/json" \
  -d '{"roomNumber":"307","building":"Main Building","capacity":60,"type":"CLASSROOM"}')
echo "Response: $response"
if echo "$response" | grep -q "id"; then
    echo -e "${GREEN}✓ Classroom added successfully${NC}"
else
    echo -e "${RED}✗ Failed to add classroom${NC}"
fi
echo ""

echo "5. Adding Teacher..."
response=$(curl -s -X POST $API_URL/admin/teachers \
  -H "Content-Type: application/json" \
  -d '{"name":"Dr. John Smith","username":"smith","password":"teacher123","email":"smith@college.edu","department":"Computer Science","designation":"Professor"}')
echo "Response: $response"
if echo "$response" | grep -q "id"; then
    echo -e "${GREEN}✓ Teacher added successfully${NC}"
    TEACHER_ID=$(echo "$response" | grep -o '"id":[0-9]*' | grep -o '[0-9]*')
    echo "Teacher ID: $TEACHER_ID"
else
    echo -e "${RED}✗ Failed to add teacher${NC}"
fi
echo ""

echo "6. Adding Student..."
response=$(curl -s -X POST $API_URL/admin/students \
  -H "Content-Type: application/json" \
  -d '{"name":"Alice Johnson","btId":"BT2021001","username":"alice","password":"student123","email":"alice@college.edu","branch":"CSE","semester":5}')
echo "Response: $response"
if echo "$response" | grep -q "id"; then
    echo -e "${GREEN}✓ Student added successfully${NC}"
else
    echo -e "${RED}✗ Failed to add student${NC}"
fi
echo ""

echo "7. Listing Teachers..."
response=$(curl -s $API_URL/admin/teachers)
echo "Response: $response"
if echo "$response" | grep -q "smith"; then
    echo -e "${GREEN}✓ Teachers listed successfully${NC}"
else
    echo -e "${RED}✗ Failed to list teachers${NC}"
fi
echo ""

echo "8. Listing Classrooms..."
response=$(curl -s $API_URL/admin/classrooms)
echo "Response: $response"
if echo "$response" | grep -q "307"; then
    echo -e "${GREEN}✓ Classrooms listed successfully${NC}"
else
    echo -e "${RED}✗ Failed to list classrooms${NC}"
fi
echo ""

echo "=== Test Complete ==="
