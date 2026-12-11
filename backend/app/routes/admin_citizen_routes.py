"""
Protected Administration endpoints for viewing registered Citizens and Citizen Complaints:
  - GET /api/admin/citizens
  - GET /api/admin/complaints
  - GET /api/admin/complaints/<report_id>
"""

import math
from flask import Blueprint, current_app, g, jsonify, request, send_file
from sqlalchemy import func, or_, select

from ..models import (
    Citizen,
    CitizenReportAttachment,
    CitizenReportComment,
    CitizenReportStatusHistory,
    RoadCorridor,
    RoadSegment,
)
from ..models.gis import AdminRegion, CitizenReport
from ..services.id_generation_service import IST
from ..utils.session_manager import require_admin_auth

bp = Blueprint("admin_citizens", __name__)


def _json_no_store(payload: dict, status: int = 200):
    response = jsonify(payload)
    response.status_code = status
    response.headers["Cache-Control"] = "no-store"
    return response


def _error_response(status: int, code: str, message: str, fields=None):
    body = {
        "success": False,
        "error": {"code": code, "message": message},
    }
    if fields:
        body["error"]["fields"] = fields
    return _json_no_store(body, status)


def _format_iso(dt):
    if dt is None:
        return None
    aware = dt.replace(tzinfo=IST) if dt.tzinfo is None else dt.astimezone(IST)
    return aware.isoformat()


def _parse_pagination():
    try:
        page = max(1, int(request.args.get("page", "1")))
    except ValueError:
        page = 1
    try:
        page_size = min(100, max(1, int(request.args.get("page_size", "20"))))
    except ValueError:
        page_size = 20
    return page, page_size


@bp.get("/api/admin/citizens")
@require_admin_auth
def list_admin_citizens():
    search = request.args.get("search", "").strip()
    status_filter = request.args.get("status", "").strip().upper()
    page, page_size = _parse_pagination()

    db = current_app.extensions["srams"]["database"]
    try:
        with db.session() as session:
            filters = []
            if status_filter in {"ACTIVE", "DISABLED"}:
                filters.append(Citizen.account_status == status_filter)
            if search:
                pattern = f"%{search}%"
                filters.append(
                    or_(
                        Citizen.full_name.ilike(pattern),
                        Citizen.email.ilike(pattern),
                        Citizen.mobile_number.ilike(pattern),
                    )
                )

            total_stmt = select(func.count(Citizen.citizen_id))
            if filters:
                total_stmt = total_stmt.where(*filters)
            total = int(session.execute(total_stmt).scalar() or 0)
            total_pages = max(1, math.ceil(total / page_size)) if total > 0 else 1
            page = min(page, total_pages)

            stmt = (
                select(
                    Citizen.citizen_id,
                    Citizen.full_name,
                    Citizen.email,
                    Citizen.mobile_number,
                    Citizen.account_status,
                    Citizen.created_at,
                    func.count(CitizenReport.report_id).label("complaint_count"),
                )
                .outerjoin(CitizenReport, CitizenReport.citizen_id == Citizen.citizen_id)
            )
            if filters:
                stmt = stmt.where(*filters)
            stmt = (
                stmt.group_by(Citizen.citizen_id)
                .order_by(Citizen.created_at.desc())
                .offset((page - 1) * page_size)
                .limit(page_size)
            )
            rows = session.execute(stmt).all()
            citizens = [
                {
                    "citizen_id": r.citizen_id,
                    "full_name": r.full_name,
                    "email": r.email,
                    "mobile_number": r.mobile_number,
                    "account_status": r.account_status,
                    "created_at": _format_iso(r.created_at),
                    "complaint_count": int(r.complaint_count or 0),
                }
                for r in rows
            ]
    except Exception:
        current_app.logger.exception("Unexpected error listing admin citizens")
        return _error_response(
            500, "CITIZEN_LIST_FAILED", "Unable to load registered citizens right now."
        )

    return _json_no_store(
        {
            "success": True,
            "citizens": citizens,
            "total": total,
            "page": page,
            "page_size": page_size,
            "total_pages": total_pages,
        },
        status=200,
    )


@bp.get("/api/admin/complaints")
@require_admin_auth
def list_admin_complaints():
    auth_user = g.admin_auth["user"]
    search = request.args.get("search", "").strip()
    status_filter = request.args.get("status", "").strip().upper()
    page, page_size = _parse_pagination()

    db = current_app.extensions["srams"]["database"]
    try:
        with db.session() as session:
            filters = []
            if status_filter:
                filters.append(CitizenReport.complaint_status == status_filter)
            if search:
                pattern = f"%{search}%"
                filters.append(
                    or_(
                        CitizenReport.report_id.ilike(pattern),
                        CitizenReport.title.ilike(pattern),
                        CitizenReport.category.ilike(pattern),
                        CitizenReport.description.ilike(pattern),
                        Citizen.full_name.ilike(pattern),
                        RoadSegment.road_name.ilike(pattern),
                        RoadCorridor.road_name.ilike(pattern),
                    )
                )

            count_stmt = (
                select(func.count(CitizenReport.report_id))
                .outerjoin(Citizen, Citizen.citizen_id == CitizenReport.citizen_id)
                .outerjoin(RoadSegment, RoadSegment.segment_id == CitizenReport.segment_id)
                .outerjoin(RoadCorridor, RoadCorridor.road_id == CitizenReport.road_id)
            )
            if filters:
                count_stmt = count_stmt.where(*filters)
            total = int(session.execute(count_stmt).scalar() or 0)
            total_pages = max(1, math.ceil(total / page_size)) if total > 0 else 1
            page = min(page, total_pages)

            stmt = (
                select(
                    CitizenReport,
                    Citizen.full_name.label("citizen_name"),
                    RoadSegment.road_name.label("seg_road_name"),
                    RoadCorridor.road_name.label("corridor_road_name"),
                    AdminRegion.name.label("district_name"),
                )
                .outerjoin(Citizen, Citizen.citizen_id == CitizenReport.citizen_id)
                .outerjoin(RoadSegment, RoadSegment.segment_id == CitizenReport.segment_id)
                .outerjoin(RoadCorridor, RoadCorridor.road_id == CitizenReport.road_id)
                .outerjoin(
                    AdminRegion,
                    AdminRegion.region_id
                    == func.coalesce(
                        RoadSegment.district_region_id, RoadCorridor.district_region_id
                    ),
                )
            )
            if filters:
                stmt = stmt.where(*filters)
            stmt = (
                stmt.order_by(CitizenReport.submitted_at.desc())
                .offset((page - 1) * page_size)
                .limit(page_size)
            )
            rows = session.execute(stmt).all()
            dept_name = auth_user.get("department_name") or ""
            dept_district = auth_user.get("district") or ""

            complaints = [
                {
                    "report_id": r.CitizenReport.report_id,
                    "title": r.CitizenReport.title or "",
                    "category": r.CitizenReport.category or "other",
                    "description": r.CitizenReport.description or "",
                    "citizen_id": r.CitizenReport.citizen_id,
                    "citizen_name": r.citizen_name or "Unknown Citizen",
                    "road_id": r.CitizenReport.road_id,
                    "road_name": r.seg_road_name or r.corridor_road_name or "",
                    "district_name": r.district_name or dept_district,
                    "department_name": dept_name,
                    "complaint_status": r.CitizenReport.complaint_status,
                    "matching_status": r.CitizenReport.matching_status,
                    "latitude": r.CitizenReport.latitude,
                    "longitude": r.CitizenReport.longitude,
                    "submitted_at": _format_iso(r.CitizenReport.submitted_at),
                    "updated_at": _format_iso(r.CitizenReport.updated_at),
                }
                for r in rows
            ]
    except Exception:
        current_app.logger.exception("Unexpected error listing admin complaints")
        return _error_response(
            500, "COMPLAINT_LIST_FAILED", "Unable to load citizen complaints right now."
        )

    return _json_no_store(
        {
            "success": True,
            "complaints": complaints,
            "total": total,
            "page": page,
            "page_size": page_size,
            "total_pages": total_pages,
        },
        status=200,
    )


@bp.get("/api/admin/complaints/<report_id>")
@require_admin_auth
def get_admin_complaint_detail(report_id: str):
    auth_user = g.admin_auth["user"]
    db = current_app.extensions["srams"]["database"]
    try:
        with db.session() as session:
            report = session.get(CitizenReport, report_id)
            if report is None:
                return _error_response(404, "NOT_FOUND", "Complaint not found.")

            citizen = session.get(Citizen, report.citizen_id) if report.citizen_id else None
            road_name = None
            if report.segment_id:
                seg = session.get(RoadSegment, report.segment_id)
                road_name = seg.road_name if seg else None
            elif report.road_id:
                cor = session.get(RoadCorridor, report.road_id)
                road_name = cor.road_name if cor else None

            attachments = session.execute(
                select(CitizenReportAttachment)
                .where(CitizenReportAttachment.report_id == report_id)
                .order_by(CitizenReportAttachment.uploaded_at.asc())
            ).scalars().all()
            history_rows = session.execute(
                select(CitizenReportStatusHistory)
                .where(CitizenReportStatusHistory.report_id == report_id)
                .order_by(CitizenReportStatusHistory.changed_at.asc())
            ).scalars().all()
            comment_rows = session.execute(
                select(CitizenReportComment)
                .where(CitizenReportComment.report_id == report_id)
                .order_by(CitizenReportComment.created_at.asc())
            ).scalars().all()

            detail = {
                "report_id": report.report_id,
                "title": report.title or "",
                "category": report.category or "other",
                "description": report.description or "",
                "citizen_id": report.citizen_id,
                "citizen_name": citizen.full_name if citizen else "Unknown Citizen",
                "citizen_email": citizen.email if citizen else "",
                "citizen_mobile": citizen.mobile_number if citizen else "",
                "road_id": report.road_id,
                "road_name": road_name or "",
                "department_name": auth_user.get("department_name") or "",
                "district_name": auth_user.get("district") or "",
                "complaint_status": report.complaint_status,
                "matching_status": report.matching_status,
                "latitude": report.latitude,
                "longitude": report.longitude,
                "submitted_at": _format_iso(report.submitted_at),
                "updated_at": _format_iso(report.updated_at),
                "attachments": [
                    {
                        "attachment_id": a.attachment_id,
                        "original_filename": a.original_filename,
                        "mime_type": a.mime_type,
                        "file_size_bytes": a.file_size_bytes,
                        "uploaded_at": _format_iso(a.uploaded_at),
                        "url": f"/api/admin/complaints/{report.report_id}/attachments/{a.attachment_id}",
                    }
                    for a in attachments
                ],
                "status_history": [
                    {
                        "history_id": h.history_id,
                        "previous_status": h.previous_status,
                        "new_status": h.new_status,
                        "changed_by_type": h.changed_by_type,
                        "changed_at": _format_iso(h.changed_at),
                        "remarks": h.remarks or "",
                    }
                    for h in history_rows
                ],
                "comments": [
                    {
                        "comment_id": c.comment_id,
                        "author_type": c.author_type,
                        "author_name": c.author_name,
                        "message": c.message,
                        "created_at": _format_iso(c.created_at),
                    }
                    for c in comment_rows
                ],
            }
    except Exception:
        current_app.logger.exception("Unexpected error loading admin complaint %s", report_id)
        return _error_response(
            500, "COMPLAINT_FETCH_FAILED", "Unable to load complaint details right now."
        )

    return _json_no_store({"success": True, "complaint": detail}, status=200)


@bp.get("/api/admin/complaints/<report_id>/attachments/<attachment_id>")
@require_admin_auth
def serve_admin_complaint_attachment(report_id: str, attachment_id: str):
    db = current_app.extensions["srams"]["database"]
    upload_dir = current_app.extensions["srams"]["citizen_complaints"]._upload_dir
    try:
        with db.session() as session:
            att = session.get(CitizenReportAttachment, attachment_id)
            if att is None or att.report_id != report_id:
                return _error_response(404, "NOT_FOUND", "Attachment not found.")
            disk_path = (upload_dir / att.file_path).resolve()
            if not str(disk_path).startswith(str(upload_dir)) or not disk_path.is_file():
                return _error_response(404, "NOT_FOUND", "Attachment file not found.")
            mime_type = att.mime_type
            original_name = att.original_filename
    except Exception:
        current_app.logger.exception("Unexpected error serving admin complaint attachment")
        return _error_response(500, "ATTACHMENT_READ_FAILED", "Unable to retrieve photograph.")

    resp = send_file(disk_path, mimetype=mime_type, as_attachment=False, download_name=original_name)
    resp.headers["Cache-Control"] = "private, no-store"
    resp.headers["X-Content-Type-Options"] = "nosniff"
    return resp
