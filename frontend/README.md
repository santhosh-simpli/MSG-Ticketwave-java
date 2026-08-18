# TicketWave Streamlit Frontend

Run the Java backend first on `http://localhost:18080`, then start Streamlit:

```powershell
cd frontend
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
streamlit run app.py
```

Demo logins:

| Username | Password | Role |
| --- | --- | --- |
| `admin` | `admin123` | ADMIN |
| `operator` | `operator123` | OPERATOR |
| `support` | `support123` | SUPPORT |
| `customer` | `customer123` | CUSTOMER |
