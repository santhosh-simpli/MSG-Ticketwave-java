# TicketWave

## Run Scripts

Backend:

```powershell
cd backend
mvn spring-boot:run
```

Frontend:

```powershell
cd frontend
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
streamlit run app.py
```

## URLs

- Backend API: http://localhost:18080
- Swagger UI: http://localhost:18080/swagger-ui.html
- H2 Console: http://localhost:18080/h2-console
- Streamlit: http://localhost:8501
