"""End-to-end tests for the SRAMS Citizen Database Module."""

from io import BytesIO

from PIL import Image
from sqlalchemy import select

from app.models import (
    Citizen,
    CitizenNotification,
    CitizenReportAttachment,
    CitizenReportStatusHistory,
)
from app.models.gis import AdminRegion, CitizenReport, RoadCorridor, RoadSegment


def _png_bytes(color=(20, 80, 140)) -> bytes:
    buf = BytesIO()
    Image.new("RGB", (64, 64), color=color).save(buf, format="PNG")
    return buf.getvalue()


def _register_citizen(client, email="citizen1@example.com", password="Password123!"):
    return client.post(
        "/api/citizen/auth/register",
        json={
            "full_name": "Asha Patil",
            "email": email,
            "mobile_number": "+91 9876543210",
            "password": password,
        },
    )


def test_citizen_registration_login_hash_and_disabled_account(client, database):
    # 1. Registration works
    res = _register_citizen(client, email="asha@example.com", password="SecretPass123!")
    assert res.status_code == 201, res.get_json()
    data = res.get_json()
    assert data["authenticated"] is True
    citizen_id = data["citizen"]["citizen_id"]
    csrf = data["csrf_token"]

    # 2. Duplicate email prevented
    dup = _register_citizen(client, email="asha@example.com", password="SecretPass123!")
    assert dup.status_code == 409

    # 3. Password stored as secure scrypt hash
    with database.session() as session:
        row = session.get(Citizen, citizen_id)
        assert row is not None
        assert row.password_hash != "SecretPass123!"
        assert row.password_hash.startswith("scrypt:")

    # Logout
    assert client.post("/api/citizen/auth/logout", headers={"X-CSRF-Token": csrf}).status_code == 200

    # 4. Incorrect password rejected
    bad_login = client.post(
        "/api/citizen/auth/login",
        json={"email": "asha@example.com", "password": "WrongPassword!"},
    )
    assert bad_login.status_code == 401

    # 5. Correct password login works
    good_login = client.post(
        "/api/citizen/auth/login",
        json={"email": "asha@example.com", "password": "SecretPass123!"},
    )
    assert good_login.status_code == 200
    csrf2 = good_login.get_json()["csrf_token"]

    # Profile & password update
    prof = client.put(
        "/api/citizen/profile",
        json={"full_name": "Asha R. Patil", "mobile_number": "9876500000"},
        headers={"X-CSRF-Token": csrf2},
    )
    assert prof.status_code == 200
    assert prof.get_json()["citizen"]["full_name"] == "Asha R. Patil"

    pw_upd = client.put(
        "/api/citizen/profile/password",
        json={"current_password": "SecretPass123!", "new_password": "NewSecretPass123!"},
        headers={"X-CSRF-Token": csrf2},
    )
    assert pw_upd.status_code == 200

    # 6. Disabled accounts cannot log in
    dis = client.patch(
        "/api/citizen/profile/status",
        json={"account_status": "DISABLED"},
        headers={"X-CSRF-Token": csrf2},
    )
    assert dis.status_code == 200
    assert dis.get_json()["citizen"]["account_status"] == "DISABLED"

    disabled_login = client.post(
        "/api/citizen/auth/login",
        json={"email": "asha@example.com", "password": "NewSecretPass123!"},
    )
    assert disabled_login.status_code == 403


def test_citizen_complaint_gis_match_attachments_history_notifications_and_isolation(app, database):
    # Seed GIS road corridor and segment
    with database.session() as session, session.begin():
        region_id = "region-cit-test"
        corridor_id = "COR-CIT-1"
        segment_id = "SEG-CIT-1"
        session.add(
            AdminRegion(
                region_id=region_id,
                name="Pune Municipal Corporation",
                name_key="punemunicipalcorporation",
                region_type="municipality",
                geometry="POLYGON ((73.80 18.40, 73.90 18.40, 73.90 18.60, 73.80 18.60, 73.80 18.40))",
                min_lon=73.80,
                min_lat=18.40,
                max_lon=73.90,
                max_lat=18.60,
                verification_status="verified",
                activation_status="active",
            )
        )
        session.add(
            RoadCorridor(
                road_id=corridor_id,
                region_id=region_id,
                municipality_region_id=region_id,
                road_name="FC Road",
            )
        )
        session.add(
            RoadSegment(
                segment_id=segment_id,
                segment_key="seg-cit-1-key",
                osm_way_ids="7001",
                primary_osm_way_id=7001,
                highway="primary",
                road_id=corridor_id,
                road_name="FC Road",
                municipality_region_id=region_id,
                geometry="LINESTRING (73.84 18.52, 73.86 18.52)",
                min_lon=73.84,
                min_lat=18.52,
                max_lon=73.86,
                max_lat=18.52,
                segment_length_m=200.0,
                active=True,
                network_layer="motorable",
            )
        )

    c1 = app.test_client()
    c2 = app.test_client()

    r1 = _register_citizen(c1, email="cit1@example.com")
    assert r1.status_code == 201
    csrf1 = r1.get_json()["csrf_token"]
    cit1_id = r1.get_json()["citizen"]["citizen_id"]

    r2 = _register_citizen(c2, email="cit2@example.com")
    assert r2.status_code == 201
    csrf2 = r2.get_json()["csrf_token"]

    # Submit complaint with 2 photographs (multipart)
    sub = c1.post(
        "/api/citizen/complaints",
        data={
            "title": "Deep pothole on FC Road",
            "category": "pothole",
            "description": "Large pothole near bus stop causing traffic slowdown.",
            "latitude": "18.5200",
            "longitude": "73.8500",
            "photographs": [
                (BytesIO(_png_bytes((10, 20, 30))), "pothole1.png"),
                (BytesIO(_png_bytes((40, 50, 60))), "pothole2.png"),
            ],
        },
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf1},
    )
    assert sub.status_code == 201, sub.get_json()
    comp = sub.get_json()["complaint"]
    report_id = comp["report_id"]

    # GIS road matching reused existing segment_id and road_id
    assert comp["segment_id"] == segment_id
    assert comp["road_id"] == corridor_id
    assert comp["matching_status"] == "matched"
    assert comp["attachment_count"] == 2
    assert len(comp["attachments"]) == 2
    assert len(comp["status_history"]) == 1
    assert comp["status_history"][0]["new_status"] == "SUBMITTED"

    # Upload a 3rd attachment
    att_res = c1.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(_png_bytes((70, 80, 90))), "pothole3.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf1},
    )
    assert att_res.status_code == 200
    assert att_res.get_json()["complaint"]["attachment_count"] == 3

    # Serve attachment works for owner
    att_id = att_res.get_json()["complaint"]["attachments"][0]["attachment_id"]
    assert c1.get(f"/api/citizen/complaints/{report_id}/attachments/{att_id}").status_code == 200

    # Comment works
    comm = c1.post(
        f"/api/citizen/complaints/{report_id}/comments",
        json={"message": "Please inspect before evening peak hours."},
        headers={"X-CSRF-Token": csrf1},
    )
    assert comm.status_code == 201

    # Citizen 2 cannot access Citizen 1's complaint or attachments
    assert c2.get(f"/api/citizen/complaints/{report_id}").status_code == 403
    assert c2.get(f"/api/citizen/complaints/{report_id}/attachments/{att_id}").status_code == 403
    assert c2.get("/api/citizen/complaints").get_json()["complaints"] == []

    # Staff status transition creates history + notification for Citizen 1
    app.extensions["srams"]["citizen_complaints"].update_complaint_status_by_staff(
        report_id=report_id,
        new_status="UNDER_REVIEW",
        actor_type="ADMIN",
        actor_id="ADM-TEST1",
        remarks="Queued for field verification.",
    )

    notes_res = c1.get("/api/citizen/notifications")
    assert notes_res.status_code == 200
    notes = notes_res.get_json()["notifications"]
    assert len(notes) == 2
    assert notes_res.get_json()["unread_count"] == 2

    # Mark first notification read
    n_id = notes[0]["notification_id"]
    assert (
        c1.post(f"/api/citizen/notifications/{n_id}/read", headers={"X-CSRF-Token": csrf1}).status_code
        == 200
    )
    assert c1.get("/api/citizen/notifications").get_json()["unread_count"] == 1
    assert c2.get("/api/citizen/notifications").get_json()["notifications"] == []

    # Verify DB rows
    with database.session() as session:
        assert session.get(CitizenReport, report_id).citizen_id == cit1_id
        assert len(
            session.execute(
                select(CitizenReportAttachment).where(CitizenReportAttachment.report_id == report_id)
            ).all()
        ) == 3
        assert len(
            session.execute(
                select(CitizenReportStatusHistory).where(
                    CitizenReportStatusHistory.report_id == report_id
                )
            ).all()
        ) == 2
        assert len(
            session.execute(
                select(CitizenNotification).where(CitizenNotification.citizen_id == cit1_id)
            ).all()
        ) == 2


def test_citizen_android_api_contract_endpoints_and_error_guards(client):
    # 1. Unauthenticated /me returns 401
    assert client.get("/api/citizen/auth/me").status_code == 401

    # 2. Register and verify /me, /profile, health
    reg = _register_citizen(client, email="android_contract@example.com")
    assert reg.status_code == 201
    csrf = reg.get_json()["csrf_token"]

    me = client.get("/api/citizen/auth/me")
    assert me.status_code == 200
    assert me.get_json()["authenticated"] is True
    assert me.get_json()["csrf_token"] == csrf

    prof = client.get("/api/citizen/profile")
    assert prof.status_code == 200
    assert prof.get_json()["citizen"]["email"] == "android_contract@example.com"

    assert client.get("/api/locations/health").status_code == 200

    # 3. Missing CSRF token on mutating endpoint is rejected with 403 CSRF_INVALID
    no_csrf = client.post(
        "/api/citizen/complaints",
        json={
            "title": "Broken culvert",
            "category": "drainage_blockage",
            "description": "Culvert cover is damaged near main intersection.",
            "latitude": 18.52,
            "longitude": 73.85,
        },
    )
    assert no_csrf.status_code == 403
    assert no_csrf.get_json()["error"]["code"] == "CSRF_INVALID"

    # 4. Invalid file extension is rejected with 400 VALIDATION_ERROR
    bad_file = client.post(
        "/api/citizen/complaints",
        data={
            "title": "Broken culvert",
            "category": "drainage_blockage",
            "description": "Culvert cover is damaged near main intersection.",
            "latitude": "18.52",
            "longitude": "73.85",
            "photographs": (BytesIO(b"not an image"), "notes.txt"),
        },
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert bad_file.status_code == 400
    assert bad_file.get_json()["error"]["code"] == "VALIDATION_ERROR"

    # 5. Unmatched coordinates still preserve complaint and return detail, history, comments, read-all
    sub = client.post(
        "/api/citizen/complaints",
        data={
            "title": "Waterlogging near outer ring",
            "category": "waterlogging",
            "description": "Standing water blocking left lane after rainfall.",
            "latitude": "18.7000",
            "longitude": "73.9900",
            "location_accuracy_m": "10.0",
        },
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert sub.status_code == 201
    comp = sub.get_json()["complaint"]
    report_id = comp["report_id"]
    assert comp["road_id"] is None
    assert comp["segment_id"] is None

    assert client.get(f"/api/citizen/complaints/{report_id}").status_code == 200
    hist = client.get(f"/api/citizen/complaints/{report_id}/history")
    assert hist.status_code == 200
    assert len(hist.get_json()["history"]) == 1

    assert (
        client.post(
            f"/api/citizen/complaints/{report_id}/comments",
            json={"message": "Water level is rising."},
            headers={"X-CSRF-Token": csrf},
        ).status_code
        == 201
    )
    comments = client.get(f"/api/citizen/complaints/{report_id}/comments")
    assert comments.status_code == 200
    assert len(comments.get_json()["comments"]) == 1

    read_all = client.post("/api/citizen/notifications/read-all", headers={"X-CSRF-Token": csrf})
    assert read_all.status_code == 200
    assert read_all.get_json()["updated_count"] == 1

    # 6. Logout revokes session
    assert client.post("/api/citizen/auth/logout", headers={"X-CSRF-Token": csrf}).status_code == 200
    assert client.get("/api/citizen/auth/me").status_code == 401


def _seed_citizen_gis_segment(database, segment_id="SEG-ATT-1", corridor_id="COR-ATT-1"):
    with database.session() as session, session.begin():
        region_id = f"reg-{segment_id}"
        session.add(
            AdminRegion(
                region_id=region_id,
                name="Pune Municipal Corporation",
                name_key="punemunicipalcorporation",
                region_type="municipality",
                geometry="POLYGON ((73.80 18.40, 73.90 18.40, 73.90 18.60, 73.80 18.60, 73.80 18.40))",
                min_lon=73.80,
                min_lat=18.40,
                max_lon=73.90,
                max_lat=18.60,
                verification_status="verified",
                activation_status="active",
            )
        )
        session.add(
            RoadCorridor(
                road_id=corridor_id,
                region_id=region_id,
                municipality_region_id=region_id,
                road_name="JM Road",
            )
        )
        session.add(
            RoadSegment(
                segment_id=segment_id,
                segment_key=f"{segment_id.lower()}-key",
                osm_way_ids="8001",
                primary_osm_way_id=8001,
                highway="primary",
                road_id=corridor_id,
                road_name="JM Road",
                municipality_region_id=region_id,
                geometry="LINESTRING (73.84 18.52, 73.86 18.52)",
                min_lon=73.84,
                min_lat=18.52,
                max_lon=73.86,
                max_lat=18.52,
                segment_length_m=200.0,
                active=True,
                network_layer="motorable",
            )
        )


def test_android_separate_attachment_upload_triggers_ai_and_recalculates_rps(app, database, monkeypatch):
    from types import SimpleNamespace
    from app.models.gis import AiDetectionResult

    _seed_citizen_gis_segment(database, segment_id="SEG-ATT-AI", corridor_id="COR-ATT-AI")
    c = app.test_client()
    reg = _register_citizen(c, email="android-ai@example.com")
    assert reg.status_code == 201
    csrf = reg.get_json()["csrf_token"]

    calls = []

    def _fake_detect(image_bytes, **kwargs):
        calls.append(len(image_bytes))
        return SimpleNamespace(
            status="completed",
            model_version="yolov8n-srams-v1",
            detections=[
                {
                    "class_id": 0,
                    "damage_type": "pothole",
                    "severity": "Immediate",
                    "confidence": 0.91,
                    "bounding_box": '{"x1": 0.1, "y1": 0.2, "x2": 0.5, "y2": 0.6}',
                    "area_percentage": 16.0,
                    "extent": "moderate",
                    "severity_score": 88.0,
                }
            ],
        )

    monkeypatch.setattr("app.services.citizen_service.detect_road_damage", _fake_detect)

    # 1. Android creates complaint first via JSON (no photos yet)
    sub = c.post(
        "/api/citizen/complaints",
        json={
            "title": "Pothole on JM Road",
            "category": "pothole",
            "description": "Large pothole near junction.",
            "latitude": 18.5200,
            "longitude": 73.8500,
        },
        headers={"X-CSRF-Token": csrf},
    )
    assert sub.status_code == 201
    comp = sub.get_json()["complaint"]
    report_id = comp["report_id"]
    assert comp["segment_id"] == "SEG-ATT-AI"
    assert len(calls) == 0

    # Without AI or engineer, segment stays unassessed
    with database.session() as session:
        seg = session.get(RoadSegment, "SEG-ATT-AI")
        assert seg.maintenance_priority == "unassessed"

    # 2. Android uploads 2 photos via separate /attachments endpoint
    img1 = _png_bytes((15, 25, 35))
    img2 = _png_bytes((45, 55, 65))
    att_res = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={
            "attachments": [
                (BytesIO(img1), "pothole_a.png"),
                (BytesIO(img2), "pothole_b.png"),
            ]
        },
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert att_res.status_code == 200, att_res.get_json()
    att_comp = att_res.get_json()["complaint"]
    assert att_comp["attachment_count"] == 2
    assert len(att_comp["ai_detections"]) == 2
    assert len(calls) == 2

    with database.session() as session:
        seg = session.get(RoadSegment, "SEG-ATT-AI")
        # E=0, M=88.0, U=25.0 -> RPS = 0.27*88 + 0.20*25 = 28.76
        assert seg.maintenance_priority == "low"
        assert seg.maintenance_priority_score == 28.76
        dets = session.execute(
            select(AiDetectionResult).where(AiDetectionResult.report_id == report_id)
        ).scalars().all()
        assert len(dets) == 2
        assert all(d.segment_id == "SEG-ATT-AI" for d in dets)

    # 3. Repeated upload of exact same file must NOT duplicate attachments or AI detections
    dup_res = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(img1), "pothole_a.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert dup_res.status_code == 200
    assert dup_res.get_json()["complaint"]["attachment_count"] == 2
    assert len(dup_res.get_json()["complaint"]["ai_detections"]) == 2
    assert len(calls) == 2


def test_android_attachment_upload_ai_failure_disabled_and_invalid_image(app, database, monkeypatch):
    from types import SimpleNamespace

    _seed_citizen_gis_segment(database, segment_id="SEG-ATT-ERR", corridor_id="COR-ATT-ERR")
    c = app.test_client()
    reg = _register_citizen(c, email="android-err@example.com")
    csrf = reg.get_json()["csrf_token"]

    sub = c.post(
        "/api/citizen/complaints",
        json={
            "title": "Crack on JM Road",
            "category": "crack",
            "description": "Longitudinal crack.",
            "latitude": 18.5200,
            "longitude": 73.8500,
        },
        headers={"X-CSRF-Token": csrf},
    )
    assert sub.status_code == 201
    report_id = sub.get_json()["complaint"]["report_id"]

    # 1. Invalid image is rejected with 400
    bad = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(b"not-an-image"), "bad.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert bad.status_code == 400

    # 2. Failed AI inference must NOT mark processing_status as ai_processed
    monkeypatch.setattr(
        "app.services.citizen_service.detect_road_damage",
        lambda *a, **kw: SimpleNamespace(status="failed", model_version="v1", detections=[]),
    )
    fail_res = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(_png_bytes((20, 20, 20))), "fail.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert fail_res.status_code == 200
    with database.session() as session:
        rep = session.get(CitizenReport, report_id)
        assert rep.processing_status == "ai_failed"

    # 3. Missing / disabled AI model leaves status unavailable -> received (no crash)
    svc = app.extensions["srams"]["citizen_complaints"]
    orig_enabled = svc._ai_enabled
    svc._ai_enabled = False
    try:
        monkeypatch.setattr(
            "app.services.citizen_service.detect_road_damage",
            lambda *a, **kw: SimpleNamespace(status="unavailable", model_version="v1", detections=[]),
        )
        dis_res = c.post(
            f"/api/citizen/complaints/{report_id}/attachments",
            data={"attachments": (BytesIO(_png_bytes((30, 30, 30))), "disabled.png")},
            content_type="multipart/form-data",
            headers={"X-CSRF-Token": csrf},
        )
        assert dis_res.status_code == 200
        with database.session() as session:
            rep = session.get(CitizenReport, report_id)
            assert rep.processing_status == "received"
    finally:
        svc._ai_enabled = orig_enabled


def test_android_attachment_upload_real_yolov8n_weights_when_present(app, database):
    import os
    from app.gis.ai_damage_service import resolve_ai_model_path

    if not resolve_ai_model_path(None):
        return  # best.pt not present in CI environments without weights

    _seed_citizen_gis_segment(database, segment_id="SEG-ATT-REAL", corridor_id="COR-ATT-REAL")
    c = app.test_client()
    reg = _register_citizen(c, email="android-real@example.com")
    csrf = reg.get_json()["csrf_token"]

    sub = c.post(
        "/api/citizen/complaints",
        json={
            "title": "Real YOLO attachment test",
            "category": "pothole",
            "description": "Testing real best.pt via separate attachment upload.",
            "latitude": 18.5200,
            "longitude": 73.8500,
        },
        headers={"X-CSRF-Token": csrf},
    )
    assert sub.status_code == 201
    report_id = sub.get_json()["complaint"]["report_id"]

    res = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(_png_bytes((110, 110, 110))), "road.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert res.status_code == 200
    with database.session() as session:
        rep = session.get(CitizenReport, report_id)
        assert rep.processing_status == "ai_processed"
        assert os.path.isfile(resolve_ai_model_path(None))


def test_multi_batch_and_multi_image_privacy_processing_and_fail_closed(app, database, monkeypatch):
    from types import SimpleNamespace
    import app.services.citizen_service as cs_mod

    _seed_citizen_gis_segment(database, segment_id="SEG-PRIV-1", corridor_id="COR-PRIV-1")
    c = app.test_client()
    reg = _register_citizen(c, email="priv-batch@example.com")
    csrf = reg.get_json()["csrf_token"]

    sub = c.post(
        "/api/citizen/complaints",
        json={
            "title": "Multi-batch privacy check",
            "category": "pothole",
            "description": "Testing per-attachment privacy across batches.",
            "latitude": 18.5200,
            "longitude": 73.8500,
        },
        headers={"X-CSRF-Token": csrf},
    )
    assert sub.status_code == 201
    report_id = sub.get_json()["complaint"]["report_id"]

    orig_privacy = cs_mod.process_image_privacy
    privacy_calls = []
    detect_calls = []
    fail_on_bytes = set()

    def tracked_privacy(session, report_id, storage_root, image_bytes, simulate_failure=False, attachment_id=None):
        should_fail = simulate_failure or (image_bytes in fail_on_bytes)
        rec = orig_privacy(
            session,
            report_id,
            storage_root,
            image_bytes,
            simulate_failure=should_fail,
            attachment_id=attachment_id,
        )
        privacy_calls.append((attachment_id, rec.status))
        return rec

    def tracked_detect(image_bytes, *a, **kw):
        detect_calls.append(image_bytes)
        return SimpleNamespace(status="no_damage_detected", model_version="v1", detections=[])

    monkeypatch.setattr(cs_mod, "process_image_privacy", tracked_privacy)
    monkeypatch.setattr(cs_mod, "detect_road_damage", tracked_detect)

    img1 = _png_bytes((11, 22, 33))
    img2 = _png_bytes((44, 55, 66))
    img3 = _png_bytes((77, 88, 99))
    img4_fail = _png_bytes((120, 10, 10))
    img5_ok = _png_bytes((10, 120, 10))

    # 1st batch
    r1 = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(img1), "b1.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert r1.status_code == 200
    assert len(privacy_calls) == 1
    assert len(detect_calls) == 1

    # 2nd batch (separate request) must NOT skip privacy
    r2 = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(img2), "b2.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert r2.status_code == 200
    assert len(privacy_calls) == 2
    assert len(detect_calls) == 2

    # 3rd batch (separate request) must NOT skip privacy
    r3 = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(img3), "b3.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert r3.status_code == 200
    assert len(privacy_calls) == 3
    assert len(detect_calls) == 3

    # Repeated identical attachment with a different filename must NOT duplicate or re-run YOLO
    r_dup = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": (BytesIO(img2), "b2_renamed.png")},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert r_dup.status_code == 200
    assert r_dup.get_json()["complaint"]["attachment_count"] == 3
    assert len(privacy_calls) == 3
    assert len(detect_calls) == 3

    # Multi-image batch where one fails privacy and one succeeds
    fail_on_bytes.add(img4_fail)
    r4 = c.post(
        f"/api/citizen/complaints/{report_id}/attachments",
        data={"attachments": [(BytesIO(img4_fail), "fail_later.png"), (BytesIO(img5_ok), "ok_later.png")]},
        content_type="multipart/form-data",
        headers={"X-CSRF-Token": csrf},
    )
    assert r4.status_code == 200
    # Privacy ran for both new attachments (3 + 2 = 5), but YOLO ran ONLY for img5_ok (3 + 1 = 4)
    assert len(privacy_calls) == 5
    assert len(detect_calls) == 4
    assert img4_fail not in detect_calls

    atts = r4.get_json()["complaint"]["attachments"]
    fail_att = next(a for a in atts if a["original_filename"] == "fail_later.png")
    ok_att = next(a for a in atts if a["original_filename"] == "ok_later.png")

    # Failed attachment must fail closed (404) and never expose unredacted original
    assert c.get(f"/api/citizen/complaints/{report_id}/attachments/{fail_att['attachment_id']}").status_code == 404
    # Redacted attachment serves redacted JPEG (not raw PNG)
    ok_dl = c.get(f"/api/citizen/complaints/{report_id}/attachments/{ok_att['attachment_id']}")
    assert ok_dl.status_code == 200
    assert ok_dl.data != img5_ok
    assert c.get(f"/api/v1/reports/{report_id}/preview").status_code == 200
