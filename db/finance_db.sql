--
-- PostgreSQL database dump
--

\restrict LHIilmZQhxazlvTpx8RtvshaheTrZzM7WH7fHKfzCuQoHT4ZjZuWUC9cQA8Q0s0

-- Dumped from database version 17.12 (Debian 17.12-1.pgdg13+1)
-- Dumped by pg_dump version 17.12 (Debian 17.12-1.pgdg13+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: finance_refund_requests; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.finance_refund_requests (
    order_id bigint NOT NULL,
    amount numeric(12,0) NOT NULL,
    reason character varying(30) NOT NULL,
    event_id uuid NOT NULL,
    correlation_id uuid NOT NULL,
    actor_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE public.finance_refund_requests OWNER TO finance_app;

--
-- Name: flyway_schema_history; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.flyway_schema_history (
    installed_rank integer NOT NULL,
    version character varying(50),
    description character varying(200) NOT NULL,
    type character varying(20) NOT NULL,
    script character varying(1000) NOT NULL,
    checksum integer,
    installed_by character varying(100) NOT NULL,
    installed_on timestamp without time zone DEFAULT now() NOT NULL,
    execution_time integer NOT NULL,
    success boolean NOT NULL
);


ALTER TABLE public.flyway_schema_history OWNER TO finance_app;

--
-- Name: inbox_events; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.inbox_events (
    consumer_name character varying(100) NOT NULL,
    event_id uuid NOT NULL,
    processed_at timestamp with time zone NOT NULL
);


ALTER TABLE public.inbox_events OWNER TO finance_app;

--
-- Name: order_snapshots; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.order_snapshots (
    order_id bigint NOT NULL,
    store_id bigint NOT NULL,
    status character varying(30) NOT NULL,
    payment_status character varying(30) NOT NULL,
    total_amount numeric(12,0) NOT NULL,
    commission_amount numeric(12,0) NOT NULL,
    store_earning numeric(12,0) NOT NULL,
    completed_at timestamp without time zone,
    aggregate_version bigint NOT NULL,
    last_event_id uuid NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE public.order_snapshots OWNER TO finance_app;

--
-- Name: outbox_events; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.outbox_events (
    event_id uuid NOT NULL,
    aggregate_type character varying(80) NOT NULL,
    aggregate_id character varying(80) NOT NULL,
    aggregate_version bigint NOT NULL,
    event_type character varying(100) NOT NULL,
    schema_version integer DEFAULT 1 NOT NULL,
    payload jsonb NOT NULL,
    occurred_at timestamp with time zone NOT NULL,
    published_at timestamp with time zone,
    attempts integer DEFAULT 0 NOT NULL,
    next_attempt_at timestamp with time zone,
    last_error text,
    claim_token uuid,
    claimed_until timestamp with time zone
);


ALTER TABLE public.outbox_events OWNER TO finance_app;

--
-- Name: payment_inquiry_attempts; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.payment_inquiry_attempts (
    request_id uuid NOT NULL,
    payment_id bigint NOT NULL,
    actor_id bigint,
    requested_at timestamp with time zone NOT NULL,
    completed_at timestamp with time zone,
    outcome character varying(24) NOT NULL,
    result_code character varying(64),
    gateway_status character varying(10)
);


ALTER TABLE public.payment_inquiry_attempts OWNER TO finance_app;

--
-- Name: payment_reconciliations; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.payment_reconciliations (
    payment_id bigint NOT NULL,
    state character varying(24) DEFAULT 'WAITING'::character varying NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    next_attempt_at timestamp with time zone,
    last_checked_at timestamp with time zone,
    last_code character varying(64),
    claim_token uuid,
    claim_until timestamp with time zone,
    CONSTRAINT chk_reconciliation_state CHECK (((state)::text = ANY ((ARRAY['WAITING'::character varying, 'IN_PROGRESS'::character varying, 'RETRY'::character varying, 'MANUAL_REVIEW'::character varying, 'RESOLVED'::character varying])::text[])))
);


ALTER TABLE public.payment_reconciliations OWNER TO finance_app;

--
-- Name: payments; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.payments (
    id bigint NOT NULL,
    order_id bigint NOT NULL,
    amount numeric(12,0) NOT NULL,
    txn_ref character varying(64) NOT NULL,
    gateway_txn_no character varying(64),
    bank_code character varying(20),
    response_code character varying(10),
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    paid_at timestamp without time zone,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    customer_id bigint,
    idempotency_key character varying(100),
    payment_url text,
    expires_at timestamp without time zone,
    aggregate_version bigint DEFAULT 1 NOT NULL,
    gateway_create_date character varying(14),
    payment_method character varying(20) DEFAULT 'VNPAY'::character varying NOT NULL
);


ALTER TABLE public.payments OWNER TO finance_app;

--
-- Name: payments_id_seq; Type: SEQUENCE; Schema: public; Owner: finance_app
--

ALTER TABLE public.payments ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.payments_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: payout_items; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.payout_items (
    payout_id bigint NOT NULL,
    order_id bigint NOT NULL,
    gross_amount numeric(12,0) NOT NULL,
    commission_amount numeric(12,0) NOT NULL,
    net_amount numeric(12,0) NOT NULL,
    active boolean DEFAULT true NOT NULL
);


ALTER TABLE public.payout_items OWNER TO finance_app;

--
-- Name: payouts; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.payouts (
    id bigint NOT NULL,
    payout_code character varying(30) NOT NULL,
    store_id bigint NOT NULL,
    period_from date NOT NULL,
    period_to date NOT NULL,
    order_count integer NOT NULL,
    gross_amount numeric(14,0) NOT NULL,
    commission_amount numeric(14,0) NOT NULL,
    net_amount numeric(14,0) NOT NULL,
    bank_name character varying(100) NOT NULL,
    bank_account_no character varying(30) NOT NULL,
    bank_account_name character varying(100) NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    transfer_ref character varying(100),
    note character varying(255),
    created_by bigint NOT NULL,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    paid_by bigint,
    paid_at timestamp without time zone,
    idempotency_key character varying(100),
    CONSTRAINT chk_payout_money CHECK (((order_count > 0) AND (net_amount > (0)::numeric) AND (net_amount = (gross_amount - commission_amount)))),
    CONSTRAINT chk_payout_paid CHECK ((((status)::text <> 'PAID'::text) OR ((paid_at IS NOT NULL) AND (transfer_ref IS NOT NULL)))),
    CONSTRAINT chk_payout_period CHECK ((period_to >= period_from))
);


ALTER TABLE public.payouts OWNER TO finance_app;

--
-- Name: payouts_id_seq; Type: SEQUENCE; Schema: public; Owner: finance_app
--

ALTER TABLE public.payouts ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.payouts_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: refunds; Type: TABLE; Schema: public; Owner: finance_app
--

CREATE TABLE public.refunds (
    id bigint NOT NULL,
    refund_code character varying(30) NOT NULL,
    order_id bigint NOT NULL,
    payment_id bigint NOT NULL,
    amount numeric(12,0) NOT NULL,
    reason character varying(30) NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    gateway_ref character varying(100),
    note character varying(255),
    requested_by bigint,
    requested_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    processed_by bigint,
    processed_at timestamp without time zone,
    aggregate_version bigint DEFAULT 1 NOT NULL,
    CONSTRAINT chk_refund_amount CHECK ((amount > (0)::numeric)),
    CONSTRAINT chk_refund_done CHECK ((((status)::text <> 'COMPLETED'::text) OR ((processed_at IS NOT NULL) AND (gateway_ref IS NOT NULL))))
);


ALTER TABLE public.refunds OWNER TO finance_app;

--
-- Name: refunds_id_seq; Type: SEQUENCE; Schema: public; Owner: finance_app
--

ALTER TABLE public.refunds ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.refunds_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Data for Name: finance_refund_requests; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.finance_refund_requests (order_id, amount, reason, event_id, correlation_id, actor_id, created_at) FROM stdin;
15	163000	CUSTOMER_CANCELLED	139e1d6a-ffd0-4cf7-a844-1bfb09f406b0	50b773cd-ea3e-4d97-ac0c-97251bcb1e16	5	2026-12-11 00:41:26.60391+07
21	12000	CUSTOMER_CANCELLED	245efecb-4ddf-4262-9dfd-04853dfe859c	172a24c9-559a-4e64-8856-776f239bc56d	10	2026-12-11 08:50:03.659695+07
23	12000	CUSTOMER_CANCELLED	e7dd0ea3-ead3-49fe-b04a-3984b8ec355b	e470f9ee-c887-420a-bbc8-1de3d250b220	12	2026-12-11 10:28:09.662983+07
25	20000	CUSTOMER_CANCELLED	04ffa1db-15f7-42b6-9a11-d8b789621b2b	b50e1db0-0a10-45a9-80e6-0a9aca479f1d	12	2026-12-11 10:59:12.02573+07
26	40000	CUSTOMER_CANCELLED	3747dd7e-69c4-48b0-b4c5-e45970addaa2	f6a19e99-daa0-43b0-b2d4-4d53e50bcdf6	5	2026-12-11 13:26:38.915163+07
\.


--
-- Data for Name: flyway_schema_history; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) FROM stdin;
1	1	baseline	SQL	V1__baseline.sql	1313722340	finance_app	2026-12-10 19:41:34.571955	119	t
2	2	finance workflows	SQL	V2__finance_workflows.sql	-1447009382	finance_app	2026-12-10 19:41:35.002073	59	t
3	3	pending payment reconciliation	SQL	V3__pending_payment_reconciliation.sql	102745460	finance_app	2026-12-10 19:41:35.165273	52	t
4	4	payment method	SQL	V4__payment_method.sql	1478541859	finance_app	2026-12-10 19:41:35.277827	47	t
\.


--
-- Data for Name: inbox_events; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.inbox_events (consumer_name, event_id, processed_at) FROM stdin;
finance.order-snapshots	1ca0bc0a-ebe1-4a16-8358-020ac17b1775	2026-12-10 20:55:14.587906+07
finance.order-snapshots	babfe98d-343a-4ec9-9c98-2265934c58d5	2026-12-10 20:55:22.625133+07
finance.order-snapshots	8c107e44-ef5d-42db-82a7-01d4207dd3c5	2026-12-10 21:00:48.975958+07
finance.order-snapshots	435a782e-f772-47fb-9fad-daedbcee8857	2026-12-10 21:00:51.999903+07
finance.order-snapshots	f4653365-affa-4825-b6d4-e7644bc4d962	2026-12-10 21:02:23.317294+07
finance.order-snapshots	afa83e23-53bd-43c3-9f1d-83c294e93fd9	2026-12-10 21:02:28.339418+07
finance.order-snapshots	0de0ec6c-ce4b-4caf-967f-1a6de133b708	2026-12-10 21:05:05.825658+07
finance.order-snapshots	0bc8250a-ae87-4867-8fb6-22c297356d53	2026-12-10 21:30:12.026144+07
finance.order-snapshots	193d37c9-a38f-4352-9f46-c8522f2498ed	2026-12-10 21:30:55.234384+07
finance.order-snapshots	f012e16a-67d0-4c38-a4b8-9d56b9ee4d7e	2026-12-10 21:36:13.637633+07
finance.order-snapshots	99d2ac9d-4e21-40ee-a75f-90c6ac59b229	2026-12-10 21:39:34.263673+07
finance.order-snapshots	0ff00329-c88c-428d-915e-2006c132ce2c	2026-12-10 21:46:51.642723+07
finance.order-snapshots	e9d72d2a-2c97-49ce-93fc-906d14bf2a90	2026-12-10 21:46:57.662531+07
finance.order-snapshots	83d4d32e-602c-49e8-89c1-04fc3f78903d	2026-12-10 21:47:52.838709+07
finance.order-snapshots	191bd05e-dbcc-495a-b6a2-aaa1bad2d60d	2026-12-10 21:53:35.815022+07
finance.order-snapshots	4cc746c6-36c6-457a-9530-0f04a3530b3e	2026-12-10 21:53:43.842864+07
finance.order-snapshots	6f618d77-d966-4db2-8706-c1f71a803312	2026-12-10 21:56:39.312824+07
finance.order-snapshots	d639a92c-9c3c-416a-94b7-be51e4dab6c9	2026-12-10 21:57:17.424343+07
finance.order-snapshots	029a49bc-caa8-421a-aa6b-f6fdf8da4838	2026-12-10 21:58:13.613632+07
finance.order-snapshots	85f1e2cc-2ee4-45de-b5e7-61f4a85b7604	2026-12-10 21:59:24.831402+07
finance.order-snapshots	f4760bd9-12a0-464e-9ba0-4a6294898f80	2026-12-10 22:00:08.974101+07
finance.order-snapshots	8b44f482-4591-4a4a-8f19-6b0c20eb4868	2026-12-10 22:02:00.301813+07
finance.order-snapshots	17304811-e03a-4b58-95f4-3c4357430378	2026-12-10 22:17:10.553902+07
finance.order-snapshots	3aa35167-bc6f-4c77-b671-4c71afcf16a0	2026-12-10 22:36:27.07061+07
finance.order-snapshots	a8d4cd91-b67d-45e6-97e4-d5f03a1651e7	2026-12-10 22:39:12.54133+07
finance.order-snapshots	79a8bd84-ecea-49e4-bf8c-6b2f75b0a646	2026-12-10 22:54:43.72952+07
finance.order-snapshots	a263def9-acb3-4c86-8a8b-58472f2f63a2	2026-12-10 23:20:56.796874+07
finance.order-snapshots	344a801d-1a42-4790-b309-e22af9e13b4f	2026-12-10 23:20:59.806351+07
finance.order-snapshots	b84dc6ea-a5ab-4ecc-85dc-1646e6e7de63	2026-12-10 23:32:32.006339+07
finance.order-snapshots	55b69256-1074-49a3-acdb-4ab6cb7e8a65	2026-12-10 23:32:35.00417+07
finance.order-snapshots	da0d406e-037a-43bf-9403-f2d3fb79b99d	2026-12-10 23:43:35.526578+07
finance.order-snapshots	babca80e-d0af-4d13-a66b-348be844f5bd	2026-12-10 23:43:37.533429+07
finance.order-snapshots	f5286fc0-6fb2-49da-b694-6e61a152b404	2026-12-10 23:46:26.404673+07
finance.order-snapshots	fae43c75-23a5-438e-9538-773ee3ed8483	2026-12-10 23:46:29.436459+07
finance.order-snapshots	e7b92882-771b-4e1e-9f73-99370d7f0563	2026-12-11 00:20:29.888234+07
finance.order-snapshots	257d43f6-5ed7-4df1-9b6b-565f60408391	2026-12-11 00:22:35.871395+07
finance.order-snapshots	8d1212e9-ed6a-42a7-9e21-b6e5cd2f1bc3	2026-12-11 00:41:26.592451+07
finance.refund-required	139e1d6a-ffd0-4cf7-a844-1bfb09f406b0	2026-12-11 00:41:26.60391+07
finance.order-snapshots	a0b80f67-5992-437a-98f3-6398c64f2196	2026-12-11 00:53:05.553698+07
finance.order-snapshots	2d4e2003-309e-4ce3-9c98-ce950a462a47	2026-12-11 00:53:07.568774+07
finance.order-snapshots	542b560f-b1c2-47c2-93ba-8dd65dbd42ed	2026-12-11 00:56:45.226059+07
finance.order-snapshots	f8ac7d55-e85f-4ebe-9754-fa9a5c50de60	2026-12-11 00:56:46.233772+07
finance.order-snapshots	75110ca2-1e37-4f66-89cc-8224cc7b8e62	2026-12-11 00:59:02.606049+07
finance.order-snapshots	74f43dca-beda-485f-8d2a-fc62c97e4f84	2026-12-11 00:59:04.615738+07
finance.order-snapshots	2ab389e0-39f1-458b-81b1-15ccf0b58f33	2026-12-11 01:15:10.988487+07
finance.order-snapshots	3d16b9ac-10b6-41d6-a3da-8af67a18b468	2026-12-11 01:15:11.993104+07
finance.order-snapshots	3f954b2b-a823-4d3d-9d96-4c21616e2b73	2026-12-11 01:16:17.178226+07
finance.order-snapshots	5c2480ea-4996-40dd-9e59-a17ca6dc4217	2026-12-11 01:16:28.218894+07
finance.order-snapshots	042a2220-7b56-4a34-be3d-a0fa565348bb	2026-12-11 01:16:36.248902+07
finance.order-snapshots	294cc1c8-cc09-4c3a-bf3c-788ccc6c4a13	2026-12-11 01:16:48.293671+07
finance.order-snapshots	5fd3487d-57cf-4176-b8d7-9c32f6a22985	2026-12-11 01:27:23.759197+07
finance.order-snapshots	f2c95b3c-0c7b-4f05-9a3c-19332c9c0b18	2026-12-11 08:43:02.80388+07
finance.order-snapshots	6896e220-75ac-48be-ba09-2867a7bdaca0	2026-12-11 08:44:42.989066+07
finance.order-snapshots	505eab7d-a4e2-4a50-989d-94b16c0f5c01	2026-12-11 08:45:54.141826+07
finance.order-snapshots	6b4ff119-e05f-4762-930d-b85d1662b2ff	2026-12-11 08:49:51.609198+07
finance.order-snapshots	2efb5605-bf94-41e5-a301-73043cc283af	2026-12-11 08:49:53.617513+07
finance.order-snapshots	18dc9a1b-37af-4654-a29b-85f227ac8f7a	2026-12-11 08:50:03.655155+07
finance.refund-required	245efecb-4ddf-4262-9dfd-04853dfe859c	2026-12-11 08:50:03.659695+07
finance.order-snapshots	6d126073-f098-4545-9d50-f5a78cba99b7	2026-12-11 08:52:24.93953+07
finance.order-snapshots	89297c9e-2cf9-4237-a356-2227770175f5	2026-12-11 08:58:41.644295+07
finance.order-snapshots	e49838d4-0300-4f2c-8783-ebad32428bf5	2026-12-11 08:58:43.652163+07
finance.order-snapshots	0ce0fb92-eb1f-42c6-9b3f-c8b596094985	2026-12-11 08:58:59.705807+07
finance.order-snapshots	d4d27a91-84d7-455d-bd68-05eb6d1a6fbb	2026-12-11 10:25:33.348073+07
finance.order-snapshots	e3b7f516-2286-4ec2-b9d0-503d4fcf79ee	2026-12-11 10:26:55.497614+07
finance.order-snapshots	c190ae93-c79b-49f9-8577-437c72360fb7	2026-12-11 10:28:09.652674+07
finance.refund-required	e7dd0ea3-ead3-49fe-b04a-3984b8ec355b	2026-12-11 10:28:09.662983+07
finance.order-snapshots	ba846d66-e87e-4384-9edd-a6e25bd38fe2	2026-12-11 10:30:59.975878+07
finance.order-snapshots	a2dcba81-80a4-403e-92c5-a64e867cba95	2026-12-11 10:46:11.335715+07
finance.order-snapshots	62c29aca-f640-4488-84b4-b2e7d7b23c5e	2026-12-11 10:58:02.788842+07
finance.order-snapshots	0d2d5f80-8eb4-44f8-ba9f-3e476a708cc8	2026-12-11 10:58:54.945783+07
finance.order-snapshots	0ab55e2a-e2d3-4600-abed-e792f3f12c6c	2026-12-11 10:59:12.017877+07
finance.refund-required	04ffa1db-15f7-42b6-9a11-d8b789621b2b	2026-12-11 10:59:12.02573+07
finance.order-snapshots	edbd154f-6673-4f8c-be1c-32f97ff13e65	2026-12-11 13:24:13.586642+07
finance.order-snapshots	6c68af0f-1729-4216-9349-c6e37990e39c	2026-12-11 13:25:44.773917+07
finance.order-snapshots	3c66c645-f47a-4176-894a-bf75fa61350d	2026-12-11 13:26:38.910054+07
finance.refund-required	3747dd7e-69c4-48b0-b4c5-e45970addaa2	2026-12-11 13:26:38.915163+07
finance.order-snapshots	54a1b87d-aebc-4c39-851b-b22f495daf92	2026-12-11 14:39:28.722122+07
finance.order-snapshots	a8b85b2c-efb1-4053-ae60-e82b187eaae6	2026-12-11 14:39:55.779052+07
finance.order-snapshots	272fec5e-f0ba-43c8-ae1b-df028a8d8ca3	2026-12-11 14:42:14.057131+07
\.


--
-- Data for Name: order_snapshots; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.order_snapshots (order_id, store_id, status, payment_status, total_amount, commission_amount, store_earning, completed_at, aggregate_version, last_event_id, updated_at) FROM stdin;
1	1	CONFIRMED	PAID	40000	6000	34000	\N	2	babfe98d-343a-4ec9-9c98-2265934c58d5	2026-12-10 20:55:22.637881+07
2	1	CONFIRMED	PAID	90000	13500	76500	\N	2	435a782e-f772-47fb-9fad-daedbcee8857	2026-12-10 21:00:52.005158+07
3	1	COMPLETED	PAID	20000	3000	17000	2026-12-10 21:05:04.960037	3	0de0ec6c-ce4b-4caf-967f-1a6de133b708	2026-12-10 21:05:05.830927+07
23	3	CANCELLED	REFUND_PENDING	12000	1800	10200	\N	3	c190ae93-c79b-49f9-8577-437c72360fb7	2026-12-11 10:28:09.658105+07
4	1	COMPLETED	PAID	20000	3000	17000	2026-12-10 21:47:52.484202	3	83d4d32e-602c-49e8-89c1-04fc3f78903d	2026-12-10 21:47:52.842169+07
6	2	COMPLETED	PAID	69000	10350	58650	2026-12-10 21:53:34.816873	3	191bd05e-dbcc-495a-b6a2-aaa1bad2d60d	2026-12-10 21:53:35.824935+07
5	2	COMPLETED	PAID	69000	10350	58650	2026-12-10 21:53:43.173284	3	4cc746c6-36c6-457a-9530-0f04a3530b3e	2026-12-10 21:53:43.845515+07
24	3	EXPIRED	UNPAID	10000	1500	8500	\N	2	a2dcba81-80a4-403e-92c5-a64e867cba95	2026-12-11 10:46:11.444833+07
7	2	COMPLETED	PAID	39000	5850	33150	2026-12-10 21:58:13.115104	3	029a49bc-caa8-421a-aa6b-f6fdf8da4838	2026-12-10 21:58:13.620883+07
9	1	EXPIRED	UNPAID	30000	4500	25500	\N	2	17304811-e03a-4b58-95f4-3c4357430378	2026-12-10 22:17:10.565495+07
8	2	COMPLETED	PAID	59000	8850	50150	2026-12-10 22:36:26.424373	3	3aa35167-bc6f-4c77-b671-4c71afcf16a0	2026-12-10 22:36:27.07814+07
10	1	EXPIRED	UNPAID	60000	9000	51000	\N	2	79a8bd84-ecea-49e4-bf8c-6b2f75b0a646	2026-12-10 22:54:43.736907+07
11	2	CONFIRMED	PAID	59000	8850	50150	\N	2	344a801d-1a42-4790-b309-e22af9e13b4f	2026-12-10 23:20:59.809851+07
25	1	CANCELLED	REFUND_PENDING	20000	3000	17000	\N	3	0ab55e2a-e2d3-4600-abed-e792f3f12c6c	2026-12-11 10:59:12.021106+07
26	1	CANCELLED	REFUND_PENDING	40000	6000	34000	\N	3	3c66c645-f47a-4176-894a-bf75fa61350d	2026-12-11 13:26:38.912615+07
16	2	CONFIRMED	PAID	59000	8850	50150	\N	2	2d4e2003-309e-4ce3-9c98-ce950a462a47	2026-12-11 00:53:07.571486+07
17	2	CONFIRMED	PAID	59000	8850	50150	\N	2	f8ac7d55-e85f-4ebe-9754-fa9a5c50de60	2026-12-11 00:56:46.243319+07
18	2	CONFIRMED	PAID	59000	8850	50150	\N	2	74f43dca-beda-485f-8d2a-fc62c97e4f84	2026-12-11 00:59:04.618197+07
19	1	COMPLETED	PAID	20000	3000	17000	2026-12-11 01:16:17.018571	3	3f954b2b-a823-4d3d-9d96-4c21616e2b73	2026-12-11 01:16:17.183801+07
14	1	COMPLETED	PAID	40000	6000	34000	2026-12-11 01:16:27.275753	3	5c2480ea-4996-40dd-9e59-a17ca6dc4217	2026-12-11 01:16:28.222929+07
13	1	COMPLETED	PAID	20000	3000	17000	2026-12-11 01:16:36.141118	3	042a2220-7b56-4a34-be3d-a0fa565348bb	2026-12-11 01:16:36.252034+07
12	1	COMPLETED	PAID	20000	3000	17000	2026-12-11 01:16:48.096752	3	294cc1c8-cc09-4c3a-bf3c-788ccc6c4a13	2026-12-11 01:16:48.296341+07
15	2	CANCELLED	REFUNDED	163000	24450	138550	\N	4	5fd3487d-57cf-4176-b8d7-9c32f6a22985	2026-12-11 01:27:23.761967+07
20	3	COMPLETED	PAID	10000	1500	8500	2026-12-11 08:45:53.618292	3	505eab7d-a4e2-4a50-989d-94b16c0f5c01	2026-12-11 08:45:54.147765+07
27	1	COMPLETED	PAID	20000	3000	17000	2026-12-11 14:42:13.049587	3	272fec5e-f0ba-43c8-ae1b-df028a8d8ca3	2026-12-11 14:42:14.062023+07
21	3	CANCELLED	REFUNDED	12000	1800	10200	\N	4	6d126073-f098-4545-9d50-f5a78cba99b7	2026-12-11 08:52:24.942207+07
22	3	COMPLETED	PAID	50000	7500	42500	2026-12-11 08:58:58.825648	3	0ce0fb92-eb1f-42c6-9b3f-c8b596094985	2026-12-11 08:58:59.708573+07
\.


--
-- Data for Name: outbox_events; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.outbox_events (event_id, aggregate_type, aggregate_id, aggregate_version, event_type, schema_version, payload, occurred_at, published_at, attempts, next_attempt_at, last_error, claim_token, claimed_until) FROM stdin;
59b85fc1-236b-4469-8d43-949145b05b6e	Payment	1	1	audit.action.v1	1	{"actorId": 5, "eventId": "59b85fc1-236b-4469-8d43-949145b05b6e", "payload": {"action": "PAYMENT_CREATED", "amount": 40000, "entityId": 1, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T13:55:22.068589663Z", "aggregateId": "1", "causationId": null, "aggregateType": "Payment", "correlationId": "ba38b072-b125-490f-8b8c-5313b563284f", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 20:55:22.06859+07	2026-12-10 20:55:22.26226+07	1	\N	\N	\N	\N
20428d69-6cce-4509-8386-a2b365bead8c	Payment	2	1	audit.action.v1	1	{"actorId": 5, "eventId": "20428d69-6cce-4509-8386-a2b365bead8c", "payload": {"action": "PAYMENT_CREATED", "amount": 90000, "entityId": 2, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:00:51.006646130Z", "aggregateId": "2", "causationId": null, "aggregateType": "Payment", "correlationId": "a5746df6-275b-4f72-bf96-bc5b963a230e", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:00:51.006646+07	2026-12-10 21:00:51.333618+07	1	\N	\N	\N	\N
68214b53-5ad8-4ad8-81ba-d0b7aab512b0	Payment	1	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "68214b53-5ad8-4ad8-81ba-d0b7aab512b0", "payload": {"amount": 40000, "paidAt": "2026-12-10T13:55:22.039165238Z", "txnRef": "f99daabca4de43b7be153b3dd5c4c26c", "orderId": 1, "paymentId": 1, "gatewayTxnNo": "SIM-f99daabca4de43b7be153b3dd5c4c26c", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T13:55:22.115431569Z", "aggregateId": "1", "causationId": null, "aggregateType": "Payment", "correlationId": "ba38b072-b125-490f-8b8c-5313b563284f", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 20:55:22.115432+07	2026-12-10 20:55:22.273088+07	1	\N	\N	\N	\N
368556c8-a9fb-4e48-ad0c-d198e0cb6c2b	Payment	1	1	audit.action.v1	1	{"actorId": null, "eventId": "368556c8-a9fb-4e48-ad0c-d198e0cb6c2b", "payload": {"action": "PAYMENT_SUCCESS", "amount": 40000, "entityId": 1, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T13:55:22.118583041Z", "aggregateId": "1", "causationId": null, "aggregateType": "Payment", "correlationId": "ba38b072-b125-490f-8b8c-5313b563284f", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 20:55:22.118583+07	2026-12-10 20:55:22.281391+07	1	\N	\N	\N	\N
202d423d-b201-4f5b-a191-24b881c627d4	Payment	2	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "202d423d-b201-4f5b-a191-24b881c627d4", "payload": {"amount": 90000, "paidAt": "2026-12-10T14:00:50.996453415Z", "txnRef": "50737ec02699454886e2f8f075ba5ce7", "orderId": 2, "paymentId": 2, "gatewayTxnNo": "SIM-50737ec02699454886e2f8f075ba5ce7", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T14:00:51.020334804Z", "aggregateId": "2", "causationId": null, "aggregateType": "Payment", "correlationId": "a5746df6-275b-4f72-bf96-bc5b963a230e", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 21:00:51.020335+07	2026-12-10 21:00:51.341549+07	1	\N	\N	\N	\N
92151d2c-3091-4ce5-833e-e06c84eba828	Payment	2	1	audit.action.v1	1	{"actorId": null, "eventId": "92151d2c-3091-4ce5-833e-e06c84eba828", "payload": {"action": "PAYMENT_SUCCESS", "amount": 90000, "entityId": 2, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:00:51.021728154Z", "aggregateId": "2", "causationId": null, "aggregateType": "Payment", "correlationId": "a5746df6-275b-4f72-bf96-bc5b963a230e", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:00:51.021728+07	2026-12-10 21:00:51.357443+07	1	\N	\N	\N	\N
c9d8d293-112f-47b3-ae08-7de856fa28d5	Payment	3	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "c9d8d293-112f-47b3-ae08-7de856fa28d5", "payload": {"amount": 20000, "paidAt": "2026-12-10T14:02:26.671270129Z", "txnRef": "657502de208749e39af3e66dfba4a771", "orderId": 3, "paymentId": 3, "gatewayTxnNo": "SIM-657502de208749e39af3e66dfba4a771", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T14:02:26.694518280Z", "aggregateId": "3", "causationId": null, "aggregateType": "Payment", "correlationId": "aa89aaaf-112c-4a57-96f6-89d969603492", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 21:02:26.694518+07	2026-12-10 21:02:27.622852+07	1	\N	\N	\N	\N
f42dad80-ce27-4be3-bbd7-56871110593e	Payment	3	1	audit.action.v1	1	{"actorId": 5, "eventId": "f42dad80-ce27-4be3-bbd7-56871110593e", "payload": {"action": "PAYMENT_CREATED", "amount": 20000, "entityId": 3, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:02:26.683239011Z", "aggregateId": "3", "causationId": null, "aggregateType": "Payment", "correlationId": "aa89aaaf-112c-4a57-96f6-89d969603492", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:02:26.683239+07	2026-12-10 21:02:27.607439+07	1	\N	\N	\N	\N
4f1ef136-79b5-4436-800e-2ede1fcf4797	Payment	3	1	audit.action.v1	1	{"actorId": null, "eventId": "4f1ef136-79b5-4436-800e-2ede1fcf4797", "payload": {"action": "PAYMENT_SUCCESS", "amount": 20000, "entityId": 3, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:02:26.695770728Z", "aggregateId": "3", "causationId": null, "aggregateType": "Payment", "correlationId": "aa89aaaf-112c-4a57-96f6-89d969603492", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:02:26.695771+07	2026-12-10 21:02:27.632493+07	1	\N	\N	\N	\N
be2f6c51-de4e-4ec2-aa18-6a478880cd1a	Payment	4	1	audit.action.v1	1	{"actorId": 5, "eventId": "be2f6c51-de4e-4ec2-aa18-6a478880cd1a", "payload": {"action": "PAYMENT_CREATED", "amount": 20000, "entityId": 4, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:30:17.281106922Z", "aggregateId": "4", "causationId": null, "aggregateType": "Payment", "correlationId": "3c7ae6ea-1138-4470-a814-a4a3dbc258ac", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:30:17.281107+07	2026-12-10 21:30:18.122535+07	1	\N	\N	\N	\N
f66c33e1-987c-470b-acc6-40e3bac6ed66	Payment	4	1	audit.action.v1	1	{"actorId": null, "eventId": "f66c33e1-987c-470b-acc6-40e3bac6ed66", "payload": {"action": "PAYMENT_SUCCESS", "amount": 20000, "entityId": 4, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:30:53.367813411Z", "aggregateId": "4", "causationId": null, "aggregateType": "Payment", "correlationId": "ece8ef74-b6a4-482f-b85b-9f2cbd17cf62", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:30:53.367813+07	2026-12-10 21:30:54.309464+07	1	\N	\N	\N	\N
ba916e86-45c9-4a4c-a673-4fbc821ffac7	Payment	4	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "ba916e86-45c9-4a4c-a673-4fbc821ffac7", "payload": {"amount": 20000, "paidAt": "2026-12-10T14:30:48Z", "txnRef": "d90b908244d44607a32078928aeb8933", "orderId": 4, "paymentId": 4, "gatewayTxnNo": "15765650", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T14:30:53.365238867Z", "aggregateId": "4", "causationId": null, "aggregateType": "Payment", "correlationId": "ece8ef74-b6a4-482f-b85b-9f2cbd17cf62", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 21:30:53.365239+07	2026-12-10 21:30:54.282334+07	1	\N	\N	\N	\N
74c789d2-658b-412c-8804-f45d8895a99e	Payment	5	1	audit.action.v1	1	{"actorId": 5, "eventId": "74c789d2-658b-412c-8804-f45d8895a99e", "payload": {"action": "PAYMENT_CREATED", "amount": 69000, "entityId": 5, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:36:36.467474395Z", "aggregateId": "5", "causationId": null, "aggregateType": "Payment", "correlationId": "c0de5643-ea93-4959-ab97-2b7aaedc1b42", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:36:36.467474+07	2026-12-10 21:36:37.363493+07	1	\N	\N	\N	\N
ef36b84d-cb78-42c1-9e80-51fd4710c189	Payment	18	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "ef36b84d-cb78-42c1-9e80-51fd4710c189", "payload": {"amount": 20000, "paidAt": "2026-12-10T18:15:11.446182233Z", "txnRef": "e65bfa2e4409456bb4f88dfef23e81b5", "orderId": 19, "paymentId": 18, "gatewayTxnNo": "SIM-e65bfa2e4409456bb4f88dfef23e81b5", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T18:15:11.474771111Z", "aggregateId": "18", "causationId": null, "aggregateType": "Payment", "correlationId": "12a22e43-3514-4031-90f3-8b211ee86088", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 01:15:11.474771+07	2026-12-11 01:15:11.905315+07	1	\N	\N	\N	\N
6471490d-c7f7-47ab-80fe-1c213ace1fdf	Payment	18	1	audit.action.v1	1	{"actorId": null, "eventId": "6471490d-c7f7-47ab-80fe-1c213ace1fdf", "payload": {"action": "PAYMENT_SUCCESS", "amount": 20000, "entityId": 18, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T18:15:11.482183235Z", "aggregateId": "18", "causationId": null, "aggregateType": "Payment", "correlationId": "12a22e43-3514-4031-90f3-8b211ee86088", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 01:15:11.482183+07	2026-12-11 01:15:11.912671+07	1	\N	\N	\N	\N
1236d1e4-f797-43f2-ac8c-9297b17b4020	Payment	19	1	audit.action.v1	1	{"actorId": 10, "eventId": "1236d1e4-f797-43f2-ac8c-9297b17b4020", "payload": {"action": "PAYMENT_CREATED", "amount": 10000, "entityId": 19, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:43:04.979425067Z", "aggregateId": "19", "causationId": null, "aggregateType": "Payment", "correlationId": "c0d63363-c72b-47e4-a5bb-431ac68f98d5", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:43:04.979425+07	2026-12-11 08:43:05.746448+07	1	\N	\N	\N	\N
ab4a2a32-450e-411b-802d-05e4c640170b	Payment	18	1	audit.action.v1	1	{"actorId": 5, "eventId": "ab4a2a32-450e-411b-802d-05e4c640170b", "payload": {"action": "PAYMENT_CREATED", "amount": 20000, "entityId": 18, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T18:15:11.455690443Z", "aggregateId": "18", "causationId": null, "aggregateType": "Payment", "correlationId": "12a22e43-3514-4031-90f3-8b211ee86088", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 01:15:11.45569+07	2026-12-11 01:15:11.896448+07	1	\N	\N	\N	\N
18bf697e-1f68-4583-be7c-2ba6efb119c5	Payment	5	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "18bf697e-1f68-4583-be7c-2ba6efb119c5", "payload": {"amount": 69000, "paidAt": "2026-12-10T14:39:29Z", "txnRef": "c8472c5ec8b642c8beb47916a200d379", "orderId": 5, "paymentId": 5, "gatewayTxnNo": "15765663", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T14:39:33.637700065Z", "aggregateId": "5", "causationId": null, "aggregateType": "Payment", "correlationId": "9de860bb-e676-4ba0-a233-634f3d03cd3b", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 21:39:33.6377+07	2026-12-10 21:39:33.762178+07	1	\N	\N	\N	\N
ee1384ef-68c7-4e35-9a44-798bcfcc987a	Payment	5	1	audit.action.v1	1	{"actorId": null, "eventId": "ee1384ef-68c7-4e35-9a44-798bcfcc987a", "payload": {"action": "PAYMENT_SUCCESS", "amount": 69000, "entityId": 5, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:39:33.639199347Z", "aggregateId": "5", "causationId": null, "aggregateType": "Payment", "correlationId": "9de860bb-e676-4ba0-a233-634f3d03cd3b", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:39:33.639199+07	2026-12-10 21:39:33.774711+07	1	\N	\N	\N	\N
8934dfa1-639b-494b-b643-7725daa3ed37	Payment	6	1	audit.action.v1	1	{"actorId": null, "eventId": "8934dfa1-639b-494b-b643-7725daa3ed37", "payload": {"action": "PAYMENT_SUCCESS", "amount": 69000, "entityId": 6, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:46:56.686943825Z", "aggregateId": "6", "causationId": null, "aggregateType": "Payment", "correlationId": "ed564840-77ca-4938-9db5-359d7bdbb8f2", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:46:56.686944+07	2026-12-10 21:46:56.786358+07	1	\N	\N	\N	\N
21e10bd7-6cdb-419c-a0b4-c27a451339e3	Payment	6	1	audit.action.v1	1	{"actorId": 5, "eventId": "21e10bd7-6cdb-419c-a0b4-c27a451339e3", "payload": {"action": "PAYMENT_CREATED", "amount": 69000, "entityId": 6, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:46:56.661388628Z", "aggregateId": "6", "causationId": null, "aggregateType": "Payment", "correlationId": "ed564840-77ca-4938-9db5-359d7bdbb8f2", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:46:56.661389+07	2026-12-10 21:46:56.761985+07	1	\N	\N	\N	\N
25b8f55d-da33-4911-af8a-456474ecd6ec	Payment	6	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "25b8f55d-da33-4911-af8a-456474ecd6ec", "payload": {"amount": 69000, "paidAt": "2026-12-10T14:46:56.644943897Z", "txnRef": "545f82a25f43430d8ca4c355ee6a3aef", "orderId": 6, "paymentId": 6, "gatewayTxnNo": "SIM-545f82a25f43430d8ca4c355ee6a3aef", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T14:46:56.685360547Z", "aggregateId": "6", "causationId": null, "aggregateType": "Payment", "correlationId": "ed564840-77ca-4938-9db5-359d7bdbb8f2", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 21:46:56.685361+07	2026-12-10 21:46:56.776422+07	1	\N	\N	\N	\N
a0a7e692-7d15-4c55-b4b9-5d5d402167d1	Payment	7	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "a0a7e692-7d15-4c55-b4b9-5d5d402167d1", "payload": {"amount": 39000, "paidAt": "2026-12-10T14:57:06Z", "txnRef": "d7cdbaefd8fc45a4a1dbe778325d5853", "orderId": 7, "paymentId": 7, "gatewayTxnNo": "15765684", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T14:57:16.234689496Z", "aggregateId": "7", "causationId": null, "aggregateType": "Payment", "correlationId": "da98c854-799f-48b4-bc82-69a71f760f07", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 21:57:16.234689+07	2026-12-10 21:57:17.081166+07	1	\N	\N	\N	\N
599be2ed-c327-465d-ad8d-2708eb089fc3	Payment	7	1	audit.action.v1	1	{"actorId": 8, "eventId": "599be2ed-c327-465d-ad8d-2708eb089fc3", "payload": {"action": "PAYMENT_CREATED", "amount": 39000, "entityId": 7, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:56:40.383429943Z", "aggregateId": "7", "causationId": null, "aggregateType": "Payment", "correlationId": "074c6b98-8536-4e5b-8007-416253ddb325", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:56:40.38343+07	2026-12-10 21:56:41.003545+07	1	\N	\N	\N	\N
83c3ed21-00bf-4198-8f0f-13b08080b3af	Payment	7	1	audit.action.v1	1	{"actorId": null, "eventId": "83c3ed21-00bf-4198-8f0f-13b08080b3af", "payload": {"action": "PAYMENT_SUCCESS", "amount": 39000, "entityId": 7, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:57:16.235963159Z", "aggregateId": "7", "causationId": null, "aggregateType": "Payment", "correlationId": "da98c854-799f-48b4-bc82-69a71f760f07", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:57:16.235963+07	2026-12-10 21:57:17.092582+07	1	\N	\N	\N	\N
12ddfa0d-0f91-4250-b64d-13440120adfb	Payment	8	1	audit.action.v1	1	{"actorId": 8, "eventId": "12ddfa0d-0f91-4250-b64d-13440120adfb", "payload": {"action": "PAYMENT_CREATED", "amount": 59000, "entityId": 8, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T14:59:28.657552982Z", "aggregateId": "8", "causationId": null, "aggregateType": "Payment", "correlationId": "6735d5e7-4a57-4f31-a718-ae78dc40b2a8", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 21:59:28.657553+07	2026-12-10 21:59:29.371121+07	1	\N	\N	\N	\N
b7222b4e-00e3-4b7b-a375-0b2abe94920d	Payment	8	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "b7222b4e-00e3-4b7b-a375-0b2abe94920d", "payload": {"amount": 59000, "paidAt": "2026-12-10T15:00:03Z", "txnRef": "5cec7cbe9a804725a08b1d8ba17e0fb2", "orderId": 8, "paymentId": 8, "gatewayTxnNo": "15765688", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T15:00:08.076398135Z", "aggregateId": "8", "causationId": null, "aggregateType": "Payment", "correlationId": "8ee68e97-642c-4604-84b0-12fa2af2309f", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 22:00:08.076398+07	2026-12-10 22:00:08.451984+07	1	\N	\N	\N	\N
7df83720-e24f-44df-a593-42e8a6cbd8fc	Payment	8	1	audit.action.v1	1	{"actorId": null, "eventId": "7df83720-e24f-44df-a593-42e8a6cbd8fc", "payload": {"action": "PAYMENT_SUCCESS", "amount": 59000, "entityId": 8, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T15:00:08.077731069Z", "aggregateId": "8", "causationId": null, "aggregateType": "Payment", "correlationId": "8ee68e97-642c-4604-84b0-12fa2af2309f", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 22:00:08.077731+07	2026-12-10 22:00:08.465986+07	1	\N	\N	\N	\N
30640dc3-1af5-4f63-b17e-d126be976d46	Payment	10	1	audit.action.v1	1	{"actorId": 5, "eventId": "30640dc3-1af5-4f63-b17e-d126be976d46", "payload": {"action": "PAYMENT_CREATED", "amount": 59000, "entityId": 10, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T16:20:58.795473552Z", "aggregateId": "10", "causationId": null, "aggregateType": "Payment", "correlationId": "6ea02ba1-ecdc-43f7-a102-65d093cb99d4", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 23:20:58.795474+07	2026-12-10 23:20:59.402489+07	1	\N	\N	\N	\N
e6e07b26-70dd-4e50-8f54-3903b2baca7e	Payment	9	1	audit.action.v1	1	{"actorId": 5, "eventId": "e6e07b26-70dd-4e50-8f54-3903b2baca7e", "payload": {"action": "PAYMENT_CREATED", "amount": 30000, "entityId": 9, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T15:02:03.000823387Z", "aggregateId": "9", "causationId": null, "aggregateType": "Payment", "correlationId": "07342f20-1314-416f-b3ea-0e2c1122b309", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 22:02:03.000823+07	2026-12-10 22:02:03.700084+07	1	\N	\N	\N	\N
ac725b17-8c5a-4843-bbfb-8763b3126be0	Payment	9	1	audit.action.v1	1	{"actorId": null, "eventId": "ac725b17-8c5a-4843-bbfb-8763b3126be0", "payload": {"code": "QUERY_SIGNATURE_INVALID", "action": "PAYMENT_REVIEW_REQUIRED", "amount": 30000, "outcome": "MANUAL_REVIEW", "entityId": 9, "requestId": "3717d882-b296-4044-a01e-df95443c4e43", "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T15:14:08.283206507Z", "aggregateId": "9", "causationId": null, "aggregateType": "Payment", "correlationId": "3717d882-b296-4044-a01e-df95443c4e43", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 22:14:08.283207+07	2026-12-10 22:14:08.342162+07	1	\N	\N	\N	\N
fbda9855-928c-47d7-9546-0f9306d6043f	Payment	10	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "fbda9855-928c-47d7-9546-0f9306d6043f", "payload": {"amount": 59000, "paidAt": "2026-12-10T16:20:58.762035939Z", "txnRef": "d6defdf06655460c99a902aad3029cb8", "orderId": 11, "paymentId": 10, "gatewayTxnNo": "SIM-d6defdf06655460c99a902aad3029cb8", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T16:20:58.810813364Z", "aggregateId": "10", "causationId": null, "aggregateType": "Payment", "correlationId": "6ea02ba1-ecdc-43f7-a102-65d093cb99d4", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 23:20:58.810813+07	2026-12-10 23:20:59.424794+07	1	\N	\N	\N	\N
9d739a7c-f1d3-42dd-b14d-bac2d7976dcf	Payment	10	1	audit.action.v1	1	{"actorId": null, "eventId": "9d739a7c-f1d3-42dd-b14d-bac2d7976dcf", "payload": {"action": "PAYMENT_SUCCESS", "amount": 59000, "entityId": 10, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T16:20:58.812488098Z", "aggregateId": "10", "causationId": null, "aggregateType": "Payment", "correlationId": "6ea02ba1-ecdc-43f7-a102-65d093cb99d4", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 23:20:58.812488+07	2026-12-10 23:20:59.435559+07	1	\N	\N	\N	\N
b65b5740-57ad-4103-b9a9-49524f0a38e2	Payment	11	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "b65b5740-57ad-4103-b9a9-49524f0a38e2", "payload": {"amount": 20000, "paidAt": "2026-12-10T16:32:33.585998096Z", "txnRef": "81b771198ba04926a2240f2cc9a26e2e", "orderId": 12, "paymentId": 11, "gatewayTxnNo": "SIM-81b771198ba04926a2240f2cc9a26e2e", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T16:32:33.662591938Z", "aggregateId": "11", "causationId": null, "aggregateType": "Payment", "correlationId": "5a7bed14-0875-4290-aedb-e1bf695cb0db", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 23:32:33.662592+07	2026-12-10 23:32:34.288906+07	1	\N	\N	\N	\N
bd731010-5faf-4778-bd50-d337b4e11efa	Payment	11	1	audit.action.v1	1	{"actorId": 5, "eventId": "bd731010-5faf-4778-bd50-d337b4e11efa", "payload": {"action": "PAYMENT_CREATED", "amount": 20000, "entityId": 11, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T16:32:33.614200583Z", "aggregateId": "11", "causationId": null, "aggregateType": "Payment", "correlationId": "5a7bed14-0875-4290-aedb-e1bf695cb0db", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 23:32:33.614201+07	2026-12-10 23:32:34.27785+07	1	\N	\N	\N	\N
796db69a-4c16-4a5e-8c24-40429eeb1940	Payment	11	1	audit.action.v1	1	{"actorId": null, "eventId": "796db69a-4c16-4a5e-8c24-40429eeb1940", "payload": {"action": "PAYMENT_SUCCESS", "amount": 20000, "entityId": 11, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T16:32:33.665786605Z", "aggregateId": "11", "causationId": null, "aggregateType": "Payment", "correlationId": "5a7bed14-0875-4290-aedb-e1bf695cb0db", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 23:32:33.665787+07	2026-12-10 23:32:34.296834+07	1	\N	\N	\N	\N
f5261784-c5b1-4e79-bec0-17c8e78485b1	Payment	12	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "f5261784-c5b1-4e79-bec0-17c8e78485b1", "payload": {"amount": 20000, "paidAt": "2026-12-10T16:43:36.914925878Z", "txnRef": "48d00ad317f049bbac1a187cd42ca554", "orderId": 13, "paymentId": 12, "gatewayTxnNo": "SIM-48d00ad317f049bbac1a187cd42ca554", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T16:43:36.938668291Z", "aggregateId": "12", "causationId": null, "aggregateType": "Payment", "correlationId": "c3c5fc81-20b1-4b9c-a216-3adcc3bb623c", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 23:43:36.938668+07	2026-12-10 23:43:37.349914+07	1	\N	\N	\N	\N
299fdc4a-8578-4f94-96e8-13e5c5c44e03	Payment	12	1	audit.action.v1	1	{"actorId": null, "eventId": "299fdc4a-8578-4f94-96e8-13e5c5c44e03", "payload": {"action": "PAYMENT_SUCCESS", "amount": 20000, "entityId": 12, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T16:43:36.940060732Z", "aggregateId": "12", "causationId": null, "aggregateType": "Payment", "correlationId": "c3c5fc81-20b1-4b9c-a216-3adcc3bb623c", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 23:43:36.940061+07	2026-12-10 23:43:37.36312+07	1	\N	\N	\N	\N
993d7a63-6f97-465f-a9cf-bc6114e225d6	Payment	12	1	audit.action.v1	1	{"actorId": 5, "eventId": "993d7a63-6f97-465f-a9cf-bc6114e225d6", "payload": {"action": "PAYMENT_CREATED", "amount": 20000, "entityId": 12, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T16:43:36.927022984Z", "aggregateId": "12", "causationId": null, "aggregateType": "Payment", "correlationId": "c3c5fc81-20b1-4b9c-a216-3adcc3bb623c", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 23:43:36.927023+07	2026-12-10 23:43:37.337434+07	1	\N	\N	\N	\N
082fd8dc-c899-4f78-a512-7855ca3354e7	Payout	1	1	audit.action.v1	1	{"actorId": 3, "eventId": "082fd8dc-c899-4f78-a512-7855ca3354e7", "payload": {"action": "PAYOUT_CREATED", "amount": 119000, "entityId": 1, "entityType": "Payout"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T18:25:00.563329486Z", "aggregateId": "1", "causationId": null, "aggregateType": "Payout", "correlationId": "555a0412-05fd-4a82-a741-0d3a92828b78", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 01:25:00.563329+07	2026-12-11 01:25:01.001952+07	1	\N	\N	\N	\N
87f8416c-9de5-419f-bd28-b88898f5f52f	Refund	1	1	audit.action.v1	1	{"actorId": 1, "eventId": "87f8416c-9de5-419f-bd28-b88898f5f52f", "payload": {"action": "REFUND_COMPLETED", "amount": 163000, "entityId": 1, "entityType": "Refund"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T18:27:23.018234096Z", "aggregateId": "1", "causationId": null, "aggregateType": "Refund", "correlationId": "1c607a44-3bc1-43f0-84ab-268619e86673", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 01:27:23.018234+07	2026-12-11 01:27:23.266258+07	1	\N	\N	\N	\N
8ca23164-e9c2-41e4-9bb0-3ed159806cc5	Payout	1	1	audit.action.v1	1	{"actorId": 1, "eventId": "8ca23164-e9c2-41e4-9bb0-3ed159806cc5", "payload": {"action": "PAYOUT_PAID", "amount": 119000, "entityId": 1, "entityType": "Payout"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T18:27:07.088227690Z", "aggregateId": "1", "causationId": null, "aggregateType": "Payout", "correlationId": "76936f05-23eb-4e9e-bff9-8b01f953d8a4", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 01:27:07.088228+07	2026-12-11 01:27:07.219575+07	1	\N	\N	\N	\N
317b83b0-822c-4313-ba6f-d9ba88cc88ec	Payment	13	1	audit.action.v1	1	{"actorId": 5, "eventId": "317b83b0-822c-4313-ba6f-d9ba88cc88ec", "payload": {"action": "PAYMENT_CREATED", "amount": 40000, "entityId": 13, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T16:46:27.903250762Z", "aggregateId": "13", "causationId": null, "aggregateType": "Payment", "correlationId": "15a9eaea-90d2-4e78-bffc-968482a4d964", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 23:46:27.903251+07	2026-12-10 23:46:28.742403+07	1	\N	\N	\N	\N
daf7e7b1-19d1-4238-9d8a-cac39b222376	Payment	14	1	audit.action.v1	1	{"actorId": 5, "eventId": "daf7e7b1-19d1-4238-9d8a-cac39b222376", "payload": {"action": "PAYMENT_CREATED", "amount": 163000, "entityId": 14, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:22:34.340483219Z", "aggregateId": "14", "causationId": null, "aggregateType": "Payment", "correlationId": "e9386568-d37c-4d67-97cd-d64c2a42ca22", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:22:34.340483+07	2026-12-11 00:22:35.369874+07	1	\N	\N	\N	\N
a936bebc-9c28-48ce-b45f-1d090d47600f	Payment	13	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "a936bebc-9c28-48ce-b45f-1d090d47600f", "payload": {"amount": 40000, "paidAt": "2026-12-10T16:46:27.882928238Z", "txnRef": "84e9ab9f8ca14c8682f0ea2959204ece", "orderId": 14, "paymentId": 13, "gatewayTxnNo": "SIM-84e9ab9f8ca14c8682f0ea2959204ece", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T16:46:27.946844943Z", "aggregateId": "13", "causationId": null, "aggregateType": "Payment", "correlationId": "15a9eaea-90d2-4e78-bffc-968482a4d964", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-10 23:46:27.946845+07	2026-12-10 23:46:28.758497+07	1	\N	\N	\N	\N
b123ca90-1dde-43ef-bb44-2b949fea3df8	Payment	13	1	audit.action.v1	1	{"actorId": null, "eventId": "b123ca90-1dde-43ef-bb44-2b949fea3df8", "payload": {"action": "PAYMENT_SUCCESS", "amount": 40000, "entityId": 13, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T16:46:27.948663849Z", "aggregateId": "13", "causationId": null, "aggregateType": "Payment", "correlationId": "15a9eaea-90d2-4e78-bffc-968482a4d964", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-10 23:46:27.948664+07	2026-12-10 23:46:28.765681+07	1	\N	\N	\N	\N
c8445392-f662-47ac-9303-0f4830b188ac	Refund	1	2	refund.completed.v1	1	{"actorId": 1, "eventId": "c8445392-f662-47ac-9303-0f4830b188ac", "payload": {"amount": 163000, "orderId": 15, "refundId": 1, "gatewayRef": "de2323232", "processedAt": "2026-12-10T18:27:23.014504597Z"}, "eventType": "refund.completed.v1", "occurredAt": "2026-12-10T18:27:23.016865616Z", "aggregateId": "1", "causationId": null, "aggregateType": "Refund", "correlationId": "1c607a44-3bc1-43f0-84ab-268619e86673", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 01:27:23.016866+07	2026-12-11 01:27:23.255958+07	1	\N	\N	\N	\N
4ed0e911-ff42-4ced-a5bd-767fd8e11fcd	Payment	19	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "4ed0e911-ff42-4ced-a5bd-767fd8e11fcd", "payload": {"amount": 10000, "paidAt": "2026-12-11T01:44:42.772582036Z", "txnRef": "195797d1d5484f29a27a20598e885297", "orderId": 20, "paymentId": 19, "gatewayTxnNo": "SIM-195797d1d5484f29a27a20598e885297", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-11T01:44:42.780857610Z", "aggregateId": "19", "causationId": null, "aggregateType": "Payment", "correlationId": "cfe79d0f-23cb-49f8-a0c7-851aff95133a", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 08:44:42.780858+07	2026-12-11 08:44:42.87825+07	1	\N	\N	\N	\N
749a5460-f323-4edd-8187-7f18788eedd2	Payment	19	1	audit.action.v1	1	{"actorId": null, "eventId": "749a5460-f323-4edd-8187-7f18788eedd2", "payload": {"action": "PAYMENT_SUCCESS", "amount": 10000, "entityId": 19, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:44:42.782435137Z", "aggregateId": "19", "causationId": null, "aggregateType": "Payment", "correlationId": "cfe79d0f-23cb-49f8-a0c7-851aff95133a", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:44:42.782435+07	2026-12-11 08:44:42.883674+07	1	\N	\N	\N	\N
7480e283-4eb3-4853-8cd4-d668c3742838	Refund	2	1	audit.action.v1	1	{"actorId": 10, "eventId": "7480e283-4eb3-4853-8cd4-d668c3742838", "payload": {"action": "REFUND_REQUESTED", "amount": 12000, "entityId": 2, "entityType": "Refund"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:50:03.696016857Z", "aggregateId": "2", "causationId": null, "aggregateType": "Refund", "correlationId": "172a24c9-559a-4e64-8856-776f239bc56d", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:50:03.696017+07	2026-12-11 08:50:04.313697+07	1	\N	\N	\N	\N
45cebede-1b62-45b8-9d85-971848a99f5a	Payment	14	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "45cebede-1b62-45b8-9d85-971848a99f5a", "payload": {"amount": 163000, "paidAt": "2026-12-10T17:22:34.232708931Z", "txnRef": "e9c56746f80d4b43a469bbffd7a74d80", "orderId": 15, "paymentId": 14, "gatewayTxnNo": "SIM-e9c56746f80d4b43a469bbffd7a74d80", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T17:22:34.415175203Z", "aggregateId": "14", "causationId": null, "aggregateType": "Payment", "correlationId": "e9386568-d37c-4d67-97cd-d64c2a42ca22", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 00:22:34.415175+07	2026-12-11 00:22:35.382332+07	1	\N	\N	\N	\N
524cfa6e-1fc1-468e-9514-e17c41ce9eeb	Payment	14	1	audit.action.v1	1	{"actorId": null, "eventId": "524cfa6e-1fc1-468e-9514-e17c41ce9eeb", "payload": {"action": "PAYMENT_SUCCESS", "amount": 163000, "entityId": 14, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:22:34.419832249Z", "aggregateId": "14", "causationId": null, "aggregateType": "Payment", "correlationId": "e9386568-d37c-4d67-97cd-d64c2a42ca22", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:22:34.419832+07	2026-12-11 00:22:35.404281+07	1	\N	\N	\N	\N
36c46050-67d1-4ba3-a277-22308b4c3486	Refund	1	1	refund.requested.v1	1	{"actorId": 5, "eventId": "36c46050-67d1-4ba3-a277-22308b4c3486", "payload": {"amount": 163000, "reason": "CUSTOMER_CANCELLED", "orderId": 15, "refundId": 1, "requestedAt": "2026-12-10T17:41:26.653804919Z"}, "eventType": "refund.requested.v1", "occurredAt": "2026-12-10T17:41:26.653854672Z", "aggregateId": "1", "causationId": "139e1d6a-ffd0-4cf7-a844-1bfb09f406b0", "aggregateType": "Refund", "correlationId": "50b773cd-ea3e-4d97-ac0c-97251bcb1e16", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:41:26.653855+07	2026-12-11 00:41:27.23837+07	1	\N	\N	\N	\N
f9808d1c-f2cb-420a-8583-70c26ba0c6f5	Payment	15	1	audit.action.v1	1	{"actorId": null, "eventId": "f9808d1c-f2cb-420a-8583-70c26ba0c6f5", "payload": {"action": "PAYMENT_SUCCESS", "amount": 59000, "entityId": 15, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:53:07.325267918Z", "aggregateId": "15", "causationId": null, "aggregateType": "Payment", "correlationId": "689ad26b-aa69-43fa-941a-7166acbce801", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:53:07.325268+07	2026-12-11 00:53:07.389845+07	1	\N	\N	\N	\N
832f17a0-e7ba-48f7-8ed9-15671436ce13	Refund	1	1	audit.action.v1	1	{"actorId": 5, "eventId": "832f17a0-e7ba-48f7-8ed9-15671436ce13", "payload": {"action": "REFUND_REQUESTED", "amount": 163000, "entityId": 1, "entityType": "Refund"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:41:26.656365433Z", "aggregateId": "1", "causationId": null, "aggregateType": "Refund", "correlationId": "50b773cd-ea3e-4d97-ac0c-97251bcb1e16", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:41:26.656365+07	2026-12-11 00:41:27.24553+07	1	\N	\N	\N	\N
28c9f12f-763b-4086-aab4-e923d24096f3	Payment	15	1	audit.action.v1	1	{"actorId": 5, "eventId": "28c9f12f-763b-4086-aab4-e923d24096f3", "payload": {"action": "PAYMENT_CREATED", "amount": 59000, "entityId": 15, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:53:07.299925209Z", "aggregateId": "15", "causationId": null, "aggregateType": "Payment", "correlationId": "689ad26b-aa69-43fa-941a-7166acbce801", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:53:07.299925+07	2026-12-11 00:53:07.376021+07	1	\N	\N	\N	\N
5e36b995-b364-482a-8692-0771019971be	Payment	15	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "5e36b995-b364-482a-8692-0771019971be", "payload": {"amount": 59000, "paidAt": "2026-12-10T17:53:07.288135644Z", "txnRef": "48253781c0eb4870a16c54a909e4be17", "orderId": 16, "paymentId": 15, "gatewayTxnNo": "SIM-48253781c0eb4870a16c54a909e4be17", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T17:53:07.323663853Z", "aggregateId": "15", "causationId": null, "aggregateType": "Payment", "correlationId": "689ad26b-aa69-43fa-941a-7166acbce801", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 00:53:07.323664+07	2026-12-11 00:53:07.383714+07	1	\N	\N	\N	\N
e67d5a9c-ba2b-4ebf-8619-57440c2eb0be	Payment	16	1	audit.action.v1	1	{"actorId": 5, "eventId": "e67d5a9c-ba2b-4ebf-8619-57440c2eb0be", "payload": {"action": "PAYMENT_CREATED", "amount": 59000, "entityId": 16, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:56:45.633650259Z", "aggregateId": "16", "causationId": null, "aggregateType": "Payment", "correlationId": "839bb783-1050-4bb8-b814-afb147576231", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:56:45.63365+07	2026-12-11 00:56:45.859226+07	1	\N	\N	\N	\N
14444550-172b-4ee6-9ad3-b48cd71424e9	Payment	16	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "14444550-172b-4ee6-9ad3-b48cd71424e9", "payload": {"amount": 59000, "paidAt": "2026-12-10T17:56:45.623418155Z", "txnRef": "b798a8d7789e4eee86ab27deba9fac39", "orderId": 17, "paymentId": 16, "gatewayTxnNo": "SIM-b798a8d7789e4eee86ab27deba9fac39", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T17:56:45.642807405Z", "aggregateId": "16", "causationId": null, "aggregateType": "Payment", "correlationId": "839bb783-1050-4bb8-b814-afb147576231", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 00:56:45.642807+07	2026-12-11 00:56:45.872017+07	1	\N	\N	\N	\N
62159d13-b2f1-4faf-b56d-2ba7b0496500	Payment	16	1	audit.action.v1	1	{"actorId": null, "eventId": "62159d13-b2f1-4faf-b56d-2ba7b0496500", "payload": {"action": "PAYMENT_SUCCESS", "amount": 59000, "entityId": 16, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:56:45.663381156Z", "aggregateId": "16", "causationId": null, "aggregateType": "Payment", "correlationId": "839bb783-1050-4bb8-b814-afb147576231", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:56:45.663381+07	2026-12-11 00:56:45.893311+07	1	\N	\N	\N	\N
2776c758-d7fc-4179-8513-491bd5013e36	Payment	17	1	audit.action.v1	1	{"actorId": 5, "eventId": "2776c758-d7fc-4179-8513-491bd5013e36", "payload": {"action": "PAYMENT_CREATED", "amount": 59000, "entityId": 17, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:59:03.468194742Z", "aggregateId": "17", "causationId": null, "aggregateType": "Payment", "correlationId": "fe60ce18-f27b-4e29-b7ed-74375a9bcd3c", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:59:03.468195+07	2026-12-11 00:59:04.157274+07	1	\N	\N	\N	\N
b7ded73d-7328-48f3-8b4d-2d0ee5005d61	Payment	9	1	audit.action.v1	1	{"actorId": 1, "eventId": "b7ded73d-7328-48f3-8b4d-2d0ee5005d61", "payload": {"code": "QUERY_SIGNATURE_INVALID", "action": "PAYMENT_REVIEW_REQUIRED", "amount": 30000, "outcome": "MANUAL_REVIEW", "entityId": 9, "requestId": "7b8e4bf3-cdac-4175-aefe-6118a2980c38", "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T18:33:01.063255208Z", "aggregateId": "9", "causationId": null, "aggregateType": "Payment", "correlationId": "7b8e4bf3-cdac-4175-aefe-6118a2980c38", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 01:33:01.063255+07	2026-12-11 01:33:01.84618+07	1	\N	\N	\N	\N
4527598e-6b4b-4cd3-acdf-5bca5d8bbd83	Payment	17	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "4527598e-6b4b-4cd3-acdf-5bca5d8bbd83", "payload": {"amount": 59000, "paidAt": "2026-12-10T17:59:03.456821295Z", "txnRef": "f9fa612ecd93463fae1601af0e537515", "orderId": 18, "paymentId": 17, "gatewayTxnNo": "SIM-f9fa612ecd93463fae1601af0e537515", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-10T17:59:03.481094913Z", "aggregateId": "17", "causationId": null, "aggregateType": "Payment", "correlationId": "fe60ce18-f27b-4e29-b7ed-74375a9bcd3c", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 00:59:03.481095+07	2026-12-11 00:59:04.17041+07	1	\N	\N	\N	\N
2fe7287d-da6d-40f0-9032-abba636c3619	Payment	17	1	audit.action.v1	1	{"actorId": null, "eventId": "2fe7287d-da6d-40f0-9032-abba636c3619", "payload": {"action": "PAYMENT_SUCCESS", "amount": 59000, "entityId": 17, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T17:59:03.482733067Z", "aggregateId": "17", "causationId": null, "aggregateType": "Payment", "correlationId": "fe60ce18-f27b-4e29-b7ed-74375a9bcd3c", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 00:59:03.482733+07	2026-12-11 00:59:04.176199+07	1	\N	\N	\N	\N
3f95c74b-d8e7-4d5f-967d-10bd710fc723	Payment	9	1	audit.action.v1	1	{"actorId": 1, "eventId": "3f95c74b-d8e7-4d5f-967d-10bd710fc723", "payload": {"code": "QUERY_SIGNATURE_INVALID", "action": "PAYMENT_REVIEW_REQUIRED", "amount": 30000, "outcome": "MANUAL_REVIEW", "entityId": 9, "requestId": "6ac2a092-3798-4969-b38d-945a2c3aea5e", "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-10T18:34:33.330479069Z", "aggregateId": "9", "causationId": null, "aggregateType": "Payment", "correlationId": "6ac2a092-3798-4969-b38d-945a2c3aea5e", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 01:34:33.330479+07	2026-12-11 01:34:34.020421+07	1	\N	\N	\N	\N
1a00b9af-5e68-4464-947a-bf7e87c314da	Payment	20	1	audit.action.v1	1	{"actorId": 10, "eventId": "1a00b9af-5e68-4464-947a-bf7e87c314da", "payload": {"action": "PAYMENT_CREATED", "amount": 12000, "entityId": 20, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:49:52.704866040Z", "aggregateId": "20", "causationId": null, "aggregateType": "Payment", "correlationId": "578a0372-749f-4791-a246-4285dc3975f5", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:49:52.704866+07	2026-12-11 08:49:53.274653+07	1	\N	\N	\N	\N
7dc6c33b-ce8c-4806-8f2a-c29b52915c79	Payment	20	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "7dc6c33b-ce8c-4806-8f2a-c29b52915c79", "payload": {"amount": 12000, "paidAt": "2026-12-11T01:49:52.694913234Z", "txnRef": "95959b127a02456383c3cf87083e59b1", "orderId": 21, "paymentId": 20, "gatewayTxnNo": "SIM-95959b127a02456383c3cf87083e59b1", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-11T01:49:52.720615987Z", "aggregateId": "20", "causationId": null, "aggregateType": "Payment", "correlationId": "578a0372-749f-4791-a246-4285dc3975f5", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 08:49:52.720616+07	2026-12-11 08:49:53.279022+07	1	\N	\N	\N	\N
dbe9a1db-2be8-405a-b908-f5692d66f2f1	Refund	2	1	refund.requested.v1	1	{"actorId": 10, "eventId": "dbe9a1db-2be8-405a-b908-f5692d66f2f1", "payload": {"amount": 12000, "reason": "CUSTOMER_CANCELLED", "orderId": 21, "refundId": 2, "requestedAt": "2026-12-11T01:50:03.693837174Z"}, "eventType": "refund.requested.v1", "occurredAt": "2026-12-11T01:50:03.693877668Z", "aggregateId": "2", "causationId": "245efecb-4ddf-4262-9dfd-04853dfe859c", "aggregateType": "Refund", "correlationId": "172a24c9-559a-4e64-8856-776f239bc56d", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:50:03.693878+07	2026-12-11 08:50:04.307386+07	1	\N	\N	\N	\N
f31fd95b-9cdb-4b5f-b527-a6fda918ad64	Payment	20	1	audit.action.v1	1	{"actorId": null, "eventId": "f31fd95b-9cdb-4b5f-b527-a6fda918ad64", "payload": {"action": "PAYMENT_SUCCESS", "amount": 12000, "entityId": 20, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:49:52.721824066Z", "aggregateId": "20", "causationId": null, "aggregateType": "Payment", "correlationId": "578a0372-749f-4791-a246-4285dc3975f5", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:49:52.721824+07	2026-12-11 08:49:53.289481+07	1	\N	\N	\N	\N
f608205f-dd7d-49d7-b5eb-a95a97f7eb07	Refund	2	2	refund.completed.v1	1	{"actorId": 1, "eventId": "f608205f-dd7d-49d7-b5eb-a95a97f7eb07", "payload": {"amount": 12000, "orderId": 21, "refundId": 2, "gatewayRef": "FR-261211-8264", "processedAt": "2026-12-11T01:52:24.355632141Z"}, "eventType": "refund.completed.v1", "occurredAt": "2026-12-11T01:52:24.357755368Z", "aggregateId": "2", "causationId": null, "aggregateType": "Refund", "correlationId": "94f5967a-132f-4048-af4f-1d222092ef0b", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 08:52:24.357755+07	2026-12-11 08:52:24.473292+07	1	\N	\N	\N	\N
297c2e32-974e-4a72-847e-3c5b4d8d5233	Refund	2	1	audit.action.v1	1	{"actorId": 1, "eventId": "297c2e32-974e-4a72-847e-3c5b4d8d5233", "payload": {"action": "REFUND_COMPLETED", "amount": 12000, "entityId": 2, "entityType": "Refund"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:52:24.359264170Z", "aggregateId": "2", "causationId": null, "aggregateType": "Refund", "correlationId": "94f5967a-132f-4048-af4f-1d222092ef0b", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:52:24.359264+07	2026-12-11 08:52:24.478703+07	1	\N	\N	\N	\N
c5c497cc-b39a-4370-a122-464c705d6511	Payout	2	1	audit.action.v1	1	{"actorId": 9, "eventId": "c5c497cc-b39a-4370-a122-464c705d6511", "payload": {"action": "PAYOUT_CREATED", "amount": 8500, "entityId": 2, "entityType": "Payout"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:55:24.567445320Z", "aggregateId": "2", "causationId": null, "aggregateType": "Payout", "correlationId": "6169d43b-37db-4b83-b795-c47b7ef2596a", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:55:24.567445+07	2026-12-11 08:55:24.699975+07	1	\N	\N	\N	\N
36fee485-39fd-4f29-9102-8182e61fc47d	Payment	21	1	audit.action.v1	1	{"actorId": 10, "eventId": "36fee485-39fd-4f29-9102-8182e61fc47d", "payload": {"action": "PAYMENT_CREATED", "amount": 50000, "entityId": 21, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:58:42.413634037Z", "aggregateId": "21", "causationId": null, "aggregateType": "Payment", "correlationId": "437013f6-0a6d-44b9-b60c-fba917c73fe1", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:58:42.413634+07	2026-12-11 08:58:42.932336+07	1	\N	\N	\N	\N
a6ec6b41-4232-454e-b226-851183898f12	Payment	21	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "a6ec6b41-4232-454e-b226-851183898f12", "payload": {"amount": 50000, "paidAt": "2026-12-11T01:58:42.405175151Z", "txnRef": "6db8637774a747cfae9e51a0f1c00f0f", "orderId": 22, "paymentId": 21, "gatewayTxnNo": "SIM-6db8637774a747cfae9e51a0f1c00f0f", "paymentMethod": "MOMO"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-11T01:58:42.429547935Z", "aggregateId": "21", "causationId": null, "aggregateType": "Payment", "correlationId": "437013f6-0a6d-44b9-b60c-fba917c73fe1", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 08:58:42.429548+07	2026-12-11 08:58:42.937131+07	1	\N	\N	\N	\N
3ec087c9-4c1a-4166-93c6-dff942ec09cc	Payment	21	1	audit.action.v1	1	{"actorId": null, "eventId": "3ec087c9-4c1a-4166-93c6-dff942ec09cc", "payload": {"action": "PAYMENT_SUCCESS", "amount": 50000, "entityId": 21, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:58:42.430591730Z", "aggregateId": "21", "causationId": null, "aggregateType": "Payment", "correlationId": "437013f6-0a6d-44b9-b60c-fba917c73fe1", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:58:42.430592+07	2026-12-11 08:58:42.949685+07	1	\N	\N	\N	\N
1852ac93-c5a7-4609-ada5-c4926f06ae8f	Payout	3	1	audit.action.v1	1	{"actorId": 9, "eventId": "1852ac93-c5a7-4609-ada5-c4926f06ae8f", "payload": {"action": "PAYOUT_CREATED", "amount": 42500, "entityId": 3, "entityType": "Payout"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T01:59:25.715616882Z", "aggregateId": "3", "causationId": null, "aggregateType": "Payout", "correlationId": "57116a36-7a85-4537-ad5f-99527b464814", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 08:59:25.715617+07	2026-12-11 08:59:26.008417+07	1	\N	\N	\N	\N
20bb77d0-fc9a-474f-a706-a64799a6f9dd	Payout	3	1	audit.action.v1	1	{"actorId": 1, "eventId": "20bb77d0-fc9a-474f-a706-a64799a6f9dd", "payload": {"action": "PAYOUT_PAID", "amount": 42500, "entityId": 3, "entityType": "Payout"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T02:00:10.826514799Z", "aggregateId": "3", "causationId": null, "aggregateType": "Payout", "correlationId": "82bd730a-e1e4-4aa4-bbbd-cdce0dbfe621", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 09:00:10.826515+07	2026-12-11 09:00:11.069282+07	1	\N	\N	\N	\N
86e92d38-7a90-488b-8f0e-461640c4e758	Refund	3	1	audit.action.v1	1	{"actorId": 12, "eventId": "86e92d38-7a90-488b-8f0e-461640c4e758", "payload": {"action": "REFUND_REQUESTED", "amount": 12000, "entityId": 3, "entityType": "Refund"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T03:28:09.701363429Z", "aggregateId": "3", "causationId": null, "aggregateType": "Refund", "correlationId": "e470f9ee-c887-420a-bbc8-1de3d250b220", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 10:28:09.701363+07	2026-12-11 10:28:10.190227+07	1	\N	\N	\N	\N
83935e18-bb91-45e5-bad8-042fc2a9d739	Payout	2	1	audit.action.v1	1	{"actorId": 1, "eventId": "83935e18-bb91-45e5-bad8-042fc2a9d739", "payload": {"action": "PAYOUT_PAID", "amount": 8500, "entityId": 2, "entityType": "Payout"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T02:00:16.484689396Z", "aggregateId": "2", "causationId": null, "aggregateType": "Payout", "correlationId": "ea8186ba-06d9-4f70-9194-d40262eed980", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 09:00:16.484689+07	2026-12-11 09:00:17.081259+07	1	\N	\N	\N	\N
db9cc33d-d388-4a77-808c-167b3c94aed6	Payment	22	1	audit.action.v1	1	{"actorId": null, "eventId": "db9cc33d-d388-4a77-808c-167b3c94aed6", "payload": {"action": "PAYMENT_SUCCESS", "amount": 12000, "entityId": 22, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T03:26:54.232328410Z", "aggregateId": "22", "causationId": null, "aggregateType": "Payment", "correlationId": "0695b0b8-9317-440e-b5e0-22c465e74c19", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 10:26:54.232328+07	2026-12-11 10:26:55.090356+07	1	\N	\N	\N	\N
07343b9d-ba04-4058-9dfe-b7fcab76c35c	Payment	22	1	audit.action.v1	1	{"actorId": 12, "eventId": "07343b9d-ba04-4058-9dfe-b7fcab76c35c", "payload": {"action": "PAYMENT_CREATED", "amount": 12000, "entityId": 22, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T03:25:36.234606169Z", "aggregateId": "22", "causationId": null, "aggregateType": "Payment", "correlationId": "dea5d900-e823-4244-89ed-2a00d3685ee8", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 10:25:36.234606+07	2026-12-11 10:25:36.993789+07	1	\N	\N	\N	\N
7a562277-56ea-4f1e-be75-9c3733fd1494	Payment	22	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "7a562277-56ea-4f1e-be75-9c3733fd1494", "payload": {"amount": 12000, "paidAt": "2026-12-11T03:26:47Z", "txnRef": "0abe32b3d3e04126b419d008b9abbb04", "orderId": 23, "paymentId": 22, "gatewayTxnNo": "15766031", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-11T03:26:54.230669309Z", "aggregateId": "22", "causationId": null, "aggregateType": "Payment", "correlationId": "0695b0b8-9317-440e-b5e0-22c465e74c19", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 10:26:54.230669+07	2026-12-11 10:26:55.085197+07	1	\N	\N	\N	\N
fb06ffa1-485d-4786-8f3b-6dd309609859	Refund	3	1	refund.requested.v1	1	{"actorId": 12, "eventId": "fb06ffa1-485d-4786-8f3b-6dd309609859", "payload": {"amount": 12000, "reason": "CUSTOMER_CANCELLED", "orderId": 23, "refundId": 3, "requestedAt": "2026-12-11T03:28:09.697864169Z"}, "eventType": "refund.requested.v1", "occurredAt": "2026-12-11T03:28:09.697893054Z", "aggregateId": "3", "causationId": "e7dd0ea3-ead3-49fe-b04a-3984b8ec355b", "aggregateType": "Refund", "correlationId": "e470f9ee-c887-420a-bbc8-1de3d250b220", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 10:28:09.697893+07	2026-12-11 10:28:10.180075+07	1	\N	\N	\N	\N
56ca8652-6a9e-4251-96a6-4a65c91a918a	Payment	23	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "56ca8652-6a9e-4251-96a6-4a65c91a918a", "payload": {"amount": 20000, "paidAt": "2026-12-11T03:58:49Z", "txnRef": "7bad27bc2e354aafb7d8cf94630a18f0", "orderId": 25, "paymentId": 23, "gatewayTxnNo": "15766077", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-11T03:58:54.112349051Z", "aggregateId": "23", "causationId": null, "aggregateType": "Payment", "correlationId": "0f489b30-644e-46b3-93ac-d8a3891ae4bd", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 10:58:54.112349+07	2026-12-11 10:58:54.246875+07	1	\N	\N	\N	\N
96550534-482e-4db7-b450-28deff821641	Payment	23	1	audit.action.v1	1	{"actorId": 12, "eventId": "96550534-482e-4db7-b450-28deff821641", "payload": {"action": "PAYMENT_CREATED", "amount": 20000, "entityId": 23, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T03:58:04.902377554Z", "aggregateId": "23", "causationId": null, "aggregateType": "Payment", "correlationId": "abb1e24f-fc8c-4d72-b2f6-dc646d874b04", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 10:58:04.902378+07	2026-12-11 10:58:05.130359+07	1	\N	\N	\N	\N
367d4add-17a8-497e-9ed4-c69d74660d4d	Payment	23	1	audit.action.v1	1	{"actorId": null, "eventId": "367d4add-17a8-497e-9ed4-c69d74660d4d", "payload": {"action": "PAYMENT_SUCCESS", "amount": 20000, "entityId": 23, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T03:58:54.114703263Z", "aggregateId": "23", "causationId": null, "aggregateType": "Payment", "correlationId": "0f489b30-644e-46b3-93ac-d8a3891ae4bd", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 10:58:54.114703+07	2026-12-11 10:58:54.259953+07	1	\N	\N	\N	\N
c1fe99dc-e4e2-4414-9872-03fbbdc333f9	Refund	4	1	audit.action.v1	1	{"actorId": 12, "eventId": "c1fe99dc-e4e2-4414-9872-03fbbdc333f9", "payload": {"action": "REFUND_REQUESTED", "amount": 20000, "entityId": 4, "entityType": "Refund"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T03:59:12.057952856Z", "aggregateId": "4", "causationId": null, "aggregateType": "Refund", "correlationId": "b50e1db0-0a10-45a9-80e6-0a9aca479f1d", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 10:59:12.057953+07	2026-12-11 10:59:12.310908+07	1	\N	\N	\N	\N
55bea096-a96e-4938-ba20-4cb251b001b5	Refund	4	1	refund.requested.v1	1	{"actorId": 12, "eventId": "55bea096-a96e-4938-ba20-4cb251b001b5", "payload": {"amount": 20000, "reason": "CUSTOMER_CANCELLED", "orderId": 25, "refundId": 4, "requestedAt": "2026-12-11T03:59:12.056042884Z"}, "eventType": "refund.requested.v1", "occurredAt": "2026-12-11T03:59:12.056078067Z", "aggregateId": "4", "causationId": "04ffa1db-15f7-42b6-9a11-d8b789621b2b", "aggregateType": "Refund", "correlationId": "b50e1db0-0a10-45a9-80e6-0a9aca479f1d", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 10:59:12.056078+07	2026-12-11 10:59:12.300727+07	1	\N	\N	\N	\N
d1f3359e-9dc1-4b1a-aa9c-6948bccce256	Payment	24	1	audit.action.v1	1	{"actorId": 5, "eventId": "d1f3359e-9dc1-4b1a-aa9c-6948bccce256", "payload": {"action": "PAYMENT_CREATED", "amount": 40000, "entityId": 24, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T06:24:17.439078972Z", "aggregateId": "24", "causationId": null, "aggregateType": "Payment", "correlationId": "ce2b1c0d-9a00-4606-afb1-4c3a60d42ace", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 13:24:17.439079+07	2026-12-11 13:24:17.793477+07	1	\N	\N	\N	\N
8f49127b-2ec4-4099-8b32-d6d6a54c8f7b	Refund	5	1	refund.requested.v1	1	{"actorId": 5, "eventId": "8f49127b-2ec4-4099-8b32-d6d6a54c8f7b", "payload": {"amount": 40000, "reason": "CUSTOMER_CANCELLED", "orderId": 26, "refundId": 5, "requestedAt": "2026-12-11T06:26:38.950917808Z"}, "eventType": "refund.requested.v1", "occurredAt": "2026-12-11T06:26:38.950966571Z", "aggregateId": "5", "causationId": "3747dd7e-69c4-48b0-b4c5-e45970addaa2", "aggregateType": "Refund", "correlationId": "f6a19e99-daa0-43b0-b2d4-4d53e50bcdf6", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 13:26:38.950967+07	2026-12-11 13:26:39.012392+07	1	\N	\N	\N	\N
3f84f0c6-ebbe-4146-83be-542f94951a73	Payment	24	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "3f84f0c6-ebbe-4146-83be-542f94951a73", "payload": {"amount": 40000, "paidAt": "2026-12-11T06:25:37Z", "txnRef": "00a652759205454b89a9663c25df46be", "orderId": 26, "paymentId": 24, "gatewayTxnNo": "15766247", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-11T06:25:43.504328173Z", "aggregateId": "24", "causationId": null, "aggregateType": "Payment", "correlationId": "a9f13964-8cc8-403d-846c-d1895a5b1ab2", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 13:25:43.504328+07	2026-12-11 13:25:43.925168+07	1	\N	\N	\N	\N
280318ed-170d-4bea-bdd2-c969c1d5f683	Payment	24	1	audit.action.v1	1	{"actorId": null, "eventId": "280318ed-170d-4bea-bdd2-c969c1d5f683", "payload": {"action": "PAYMENT_SUCCESS", "amount": 40000, "entityId": 24, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T06:25:43.505873153Z", "aggregateId": "24", "causationId": null, "aggregateType": "Payment", "correlationId": "a9f13964-8cc8-403d-846c-d1895a5b1ab2", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 13:25:43.505873+07	2026-12-11 13:25:43.930925+07	1	\N	\N	\N	\N
0cedff74-6e00-4694-9b57-5e541958cb29	Refund	5	1	audit.action.v1	1	{"actorId": 5, "eventId": "0cedff74-6e00-4694-9b57-5e541958cb29", "payload": {"action": "REFUND_REQUESTED", "amount": 40000, "entityId": 5, "entityType": "Refund"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T06:26:38.952972971Z", "aggregateId": "5", "causationId": null, "aggregateType": "Refund", "correlationId": "f6a19e99-daa0-43b0-b2d4-4d53e50bcdf6", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 13:26:38.952973+07	2026-12-11 13:26:39.024201+07	1	\N	\N	\N	\N
0453afff-313b-4143-82d8-4c98d9e624cb	Payment	25	1	audit.action.v1	1	{"actorId": 5, "eventId": "0453afff-313b-4143-82d8-4c98d9e624cb", "payload": {"action": "PAYMENT_CREATED", "amount": 20000, "entityId": 25, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T07:39:30.902600187Z", "aggregateId": "25", "causationId": null, "aggregateType": "Payment", "correlationId": "027fd5e5-898a-4e46-bdb7-870d48943d10", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 14:39:30.9026+07	2026-12-11 14:39:31.64588+07	1	\N	\N	\N	\N
873d1fbb-b949-4745-baa7-92755e69aec9	Payment	25	2	payment.succeeded.v1	1	{"actorId": null, "eventId": "873d1fbb-b949-4745-baa7-92755e69aec9", "payload": {"amount": 20000, "paidAt": "2026-12-11T07:39:48Z", "txnRef": "1592754b12c943b7b4abcfef7d2ba330", "orderId": 27, "paymentId": 25, "gatewayTxnNo": "15766427", "paymentMethod": "VNPAY"}, "eventType": "payment.succeeded.v1", "occurredAt": "2026-12-11T07:39:54.785375314Z", "aggregateId": "25", "causationId": null, "aggregateType": "Payment", "correlationId": "7abfed37-bd04-4fb7-84c2-ea0614db4d93", "schemaVersion": 1, "aggregateVersion": 2}	2026-12-11 14:39:54.785375+07	2026-12-11 14:39:55.681541+07	1	\N	\N	\N	\N
3fcd9eb6-8c6a-4a28-9a31-b5299bdb9757	Payment	25	1	audit.action.v1	1	{"actorId": null, "eventId": "3fcd9eb6-8c6a-4a28-9a31-b5299bdb9757", "payload": {"action": "PAYMENT_SUCCESS", "amount": 20000, "entityId": 25, "entityType": "Payment"}, "eventType": "audit.action.v1", "occurredAt": "2026-12-11T07:39:54.787265655Z", "aggregateId": "25", "causationId": null, "aggregateType": "Payment", "correlationId": "7abfed37-bd04-4fb7-84c2-ea0614db4d93", "schemaVersion": 1, "aggregateVersion": 1}	2026-12-11 14:39:54.787266+07	2026-12-11 14:39:55.687313+07	1	\N	\N	\N	\N
\.


--
-- Data for Name: payment_inquiry_attempts; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.payment_inquiry_attempts (request_id, payment_id, actor_id, requested_at, completed_at, outcome, result_code, gateway_status) FROM stdin;
3717d882-b296-4044-a01e-df95443c4e43	9	\N	2026-12-10 22:14:07.831059+07	2026-12-10 22:14:08.27865+07	MANUAL_REVIEW	QUERY_SIGNATURE_INVALID	\N
7b8e4bf3-cdac-4175-aefe-6118a2980c38	9	1	2026-12-11 01:33:00.6098+07	2026-12-11 01:33:01.061025+07	MANUAL_REVIEW	QUERY_SIGNATURE_INVALID	\N
6ac2a092-3798-4969-b38d-945a2c3aea5e	9	1	2026-12-11 01:34:33.179842+07	2026-12-11 01:34:33.329606+07	MANUAL_REVIEW	QUERY_SIGNATURE_INVALID	\N
\.


--
-- Data for Name: payment_reconciliations; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.payment_reconciliations (payment_id, state, attempts, next_attempt_at, last_checked_at, last_code, claim_token, claim_until) FROM stdin;
9	MANUAL_REVIEW	3	2026-12-11 01:35:33.329606+07	2026-12-11 01:34:33.329606+07	QUERY_SIGNATURE_INVALID	\N	\N
\.


--
-- Data for Name: payments; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.payments (id, order_id, amount, txn_ref, gateway_txn_no, bank_code, response_code, status, paid_at, created_at, customer_id, idempotency_key, payment_url, expires_at, aggregate_version, gateway_create_date, payment_method) FROM stdin;
1	1	40000	f99daabca4de43b7be153b3dd5c4c26c	SIM-f99daabca4de43b7be153b3dd5c4c26c	MOMO	00	SUCCESS	2026-12-10 20:55:22.039165	2026-12-10 20:55:22.055609	5	5d3e3a99-ceee-486f-a390-d9a42c7fafba	SIMULATED://MOMO/f99daabca4de43b7be153b3dd5c4c26c	2026-12-10 21:10:13	2	\N	MOMO
2	2	90000	50737ec02699454886e2f8f075ba5ce7	SIM-50737ec02699454886e2f8f075ba5ce7	MOMO	00	SUCCESS	2026-12-10 21:00:50.996453	2026-12-10 21:00:51.004097	5	32e3e05e-8863-46b2-8aae-655fc70cebe0	SIMULATED://MOMO/50737ec02699454886e2f8f075ba5ce7	2026-12-10 21:15:49	2	\N	MOMO
3	3	20000	657502de208749e39af3e66dfba4a771	SIM-657502de208749e39af3e66dfba4a771	MOMO	00	SUCCESS	2026-12-10 21:02:26.67127	2026-12-10 21:02:26.680755	5	0b368de0-ffbc-4947-9ea6-0efe47440347	SIMULATED://MOMO/657502de208749e39af3e66dfba4a771	2026-12-10 21:17:23	2	\N	MOMO
4	4	20000	d90b908244d44607a32078928aeb8933	15765650	NCB	00	SUCCESS	2026-12-10 21:30:48	2026-12-10 21:30:17.265249	5	924ccc77-9039-4e9b-97fd-f1d3452925ab	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=2000000&vnp_Command=pay&vnp_CreateDate=20261210213017&vnp_CurrCode=VND&vnp_ExpireDate=20261210214011&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+4&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=d90b908244d44607a32078928aeb8933&vnp_Version=2.1.0&vnp_SecureHash=d02e29a4d26e495418e7c569e68408c85fec36dc142d5032aa02f138f61783337169f086e4a8e0cb069f0326f4cdde5893a0bc4a14fa2c7ba291a8599fef9877	2026-12-10 21:40:11	2	20261210213017	VNPAY
5	5	69000	c8472c5ec8b642c8beb47916a200d379	15765663	NCB	00	SUCCESS	2026-12-10 21:39:29	2026-12-10 21:36:36.464517	5	ea449db1-7edc-43c4-8945-3fb8ce8855cd	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=6900000&vnp_Command=pay&vnp_CreateDate=20261210213636&vnp_CurrCode=VND&vnp_ExpireDate=20261210214613&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+5&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=c8472c5ec8b642c8beb47916a200d379&vnp_Version=2.1.0&vnp_SecureHash=d0ed39937aa5db70c3c1b84e815cccd8c0582470f65d7a82d504576e12fff4804250bb6ae32a4a0a965905da809dbaecd2739370c6acbbfd340061fff761db0d	2026-12-10 21:46:13	2	20261210213636	VNPAY
6	6	69000	545f82a25f43430d8ca4c355ee6a3aef	SIM-545f82a25f43430d8ca4c355ee6a3aef	MOMO	00	SUCCESS	2026-12-10 21:46:56.644944	2026-12-10 21:46:56.657135	5	fc8b57e2-444c-47ce-a66a-3b917516cc32	SIMULATED://MOMO/545f82a25f43430d8ca4c355ee6a3aef	2026-12-10 22:01:51	2	\N	MOMO
7	7	39000	d7cdbaefd8fc45a4a1dbe778325d5853	15765684	NCB	00	SUCCESS	2026-12-10 21:57:06	2026-12-10 21:56:40.380742	8	627ac16c-6b98-4ed4-b74b-398670dda3fc	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=3900000&vnp_Command=pay&vnp_CreateDate=20261210215640&vnp_CurrCode=VND&vnp_ExpireDate=20261210220638&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+7&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=d7cdbaefd8fc45a4a1dbe778325d5853&vnp_Version=2.1.0&vnp_SecureHash=023818de13b48f94d20d0635157911168db81aba16554e7f43c090a706800967e4112bc33640252a1077d7a56ab5532de24d961e5bc42b856c7ded37a5ca0a43	2026-12-10 22:06:38	2	20261210215640	VNPAY
8	8	59000	5cec7cbe9a804725a08b1d8ba17e0fb2	15765688	NCB	00	SUCCESS	2026-12-10 22:00:03	2026-12-10 21:59:28.653516	8	a923180e-dd91-4233-a948-a23b20a5aabf	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=5900000&vnp_Command=pay&vnp_CreateDate=20261210215928&vnp_CurrCode=VND&vnp_ExpireDate=20261210220925&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+8&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=5cec7cbe9a804725a08b1d8ba17e0fb2&vnp_Version=2.1.0&vnp_SecureHash=c2b6aaf0336e5894c0e82bc11390f8ab078a320a16687dea91738a5aa23c1a768f1a9f33f3b0bc7e3bae3e627453b842f79a67a94622111f6f38bb9b73d9f6a2	2026-12-10 22:09:25	2	20261210215928	VNPAY
9	9	30000	f011a97a842c4201a41c80507927cc30	\N	\N	\N	PENDING	\N	2026-12-10 22:02:02.997375	5	90ac007e-10fd-4bd7-939f-f6e73b2053f5	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=3000000&vnp_Command=pay&vnp_CreateDate=20261210220202&vnp_CurrCode=VND&vnp_ExpireDate=20261210221200&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+9&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=f011a97a842c4201a41c80507927cc30&vnp_Version=2.1.0&vnp_SecureHash=9dc50d241bf5ad3cf7edcdf0c4262ec83663001b9955ec2b996e8d414757bbfe497cb5a65756e736612071e533023b28797a01b853dbb2196d372f2127c946a7	2026-12-10 22:12:00	1	20261210220202	VNPAY
10	11	59000	d6defdf06655460c99a902aad3029cb8	SIM-d6defdf06655460c99a902aad3029cb8	MOMO	00	SUCCESS	2026-12-10 23:20:58.762036	2026-12-10 23:20:58.778517	5	ea73df6a-b7a1-4b73-9395-b146668cbd8d	SIMULATED://MOMO/d6defdf06655460c99a902aad3029cb8	2026-12-10 23:35:56	2	\N	MOMO
11	12	20000	81b771198ba04926a2240f2cc9a26e2e	SIM-81b771198ba04926a2240f2cc9a26e2e	MOMO	00	SUCCESS	2026-12-10 23:32:33.585998	2026-12-10 23:32:33.604154	5	325fd287-04ee-4d21-82a4-650bd967b4de	SIMULATED://MOMO/81b771198ba04926a2240f2cc9a26e2e	2026-12-10 23:47:31	2	\N	MOMO
12	13	20000	48d00ad317f049bbac1a187cd42ca554	SIM-48d00ad317f049bbac1a187cd42ca554	MOMO	00	SUCCESS	2026-12-10 23:43:36.914926	2026-12-10 23:43:36.924293	5	d84a7654-68e3-4794-93be-7caa088e6e18	SIMULATED://MOMO/48d00ad317f049bbac1a187cd42ca554	2026-12-10 23:58:35	2	\N	MOMO
13	14	40000	84e9ab9f8ca14c8682f0ea2959204ece	SIM-84e9ab9f8ca14c8682f0ea2959204ece	MOMO	00	SUCCESS	2026-12-10 23:46:27.882928	2026-12-10 23:46:27.897679	5	07b0ca5c-e1b5-4b9e-be02-d328ad460470	SIMULATED://MOMO/84e9ab9f8ca14c8682f0ea2959204ece	2026-12-11 00:01:26	2	\N	MOMO
14	15	163000	e9c56746f80d4b43a469bbffd7a74d80	SIM-e9c56746f80d4b43a469bbffd7a74d80	MOMO	00	SUCCESS	2026-12-11 00:22:34.232709	2026-12-11 00:22:34.28535	5	1970376e-823f-42b5-b682-5bc75859653d	SIMULATED://MOMO/e9c56746f80d4b43a469bbffd7a74d80	2026-12-11 00:35:30	2	\N	MOMO
15	16	59000	48253781c0eb4870a16c54a909e4be17	SIM-48253781c0eb4870a16c54a909e4be17	MOMO	00	SUCCESS	2026-12-11 00:53:07.288136	2026-12-11 00:53:07.29659	5	db71069c-14dc-4818-8ddc-07e88a2f64f7	SIMULATED://MOMO/48253781c0eb4870a16c54a909e4be17	2026-12-11 01:08:05	2	\N	MOMO
16	17	59000	b798a8d7789e4eee86ab27deba9fac39	SIM-b798a8d7789e4eee86ab27deba9fac39	MOMO	00	SUCCESS	2026-12-11 00:56:45.623418	2026-12-11 00:56:45.630582	5	1d41f7b2-52d6-40a0-8c83-2313b6bb5861	SIMULATED://MOMO/b798a8d7789e4eee86ab27deba9fac39	2026-12-11 01:11:44	2	\N	MOMO
17	18	59000	f9fa612ecd93463fae1601af0e537515	SIM-f9fa612ecd93463fae1601af0e537515	MOMO	00	SUCCESS	2026-12-11 00:59:03.456821	2026-12-11 00:59:03.465067	5	15814e01-f5d7-455a-9f15-a67357276880	SIMULATED://MOMO/f9fa612ecd93463fae1601af0e537515	2026-12-11 01:14:02	2	\N	MOMO
18	19	20000	e65bfa2e4409456bb4f88dfef23e81b5	SIM-e65bfa2e4409456bb4f88dfef23e81b5	MOMO	00	SUCCESS	2026-12-11 01:15:11.446182	2026-12-11 01:15:11.452698	5	e1624b37-9751-4f74-b57b-24ed8e94dafe	SIMULATED://MOMO/e65bfa2e4409456bb4f88dfef23e81b5	2026-12-11 01:30:10	2	\N	MOMO
19	20	10000	195797d1d5484f29a27a20598e885297	SIM-195797d1d5484f29a27a20598e885297	MOMO	00	SUCCESS	2026-12-11 08:44:42.772582	2026-12-11 08:43:04.976513	10	94e1ce6e-002e-40ee-93a1-b7a100d53820	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=1000000&vnp_Command=pay&vnp_CreateDate=20261211084304&vnp_CurrCode=VND&vnp_ExpireDate=20261211085303&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+20&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=195797d1d5484f29a27a20598e885297&vnp_Version=2.1.0&vnp_SecureHash=5d5f889f349c40f71f068cff4854f14d3ba77286b7852665faeae60b923603764ad70d8d0041bfeb300784ef1d6c86321c565827a65e514fc92ca727ad78890e	2026-12-11 08:53:03	2	20261211084304	VNPAY
20	21	12000	95959b127a02456383c3cf87083e59b1	SIM-95959b127a02456383c3cf87083e59b1	MOMO	00	SUCCESS	2026-12-11 08:49:52.694913	2026-12-11 08:49:52.701083	10	7dc1944f-e3e6-4fdc-b7a9-979c7313c00c	SIMULATED://MOMO/95959b127a02456383c3cf87083e59b1	2026-12-11 09:04:51	2	\N	MOMO
21	22	50000	6db8637774a747cfae9e51a0f1c00f0f	SIM-6db8637774a747cfae9e51a0f1c00f0f	MOMO	00	SUCCESS	2026-12-11 08:58:42.405175	2026-12-11 08:58:42.411426	10	96518e5f-d2a1-4986-a78e-80aa512c5be1	SIMULATED://MOMO/6db8637774a747cfae9e51a0f1c00f0f	2026-12-11 09:13:41	2	\N	MOMO
22	23	12000	0abe32b3d3e04126b419d008b9abbb04	15766031	NCB	00	SUCCESS	2026-12-11 10:26:47	2026-12-11 10:25:36.231872	12	19736706-3a7a-4d0b-bea1-a13627c81101	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=1200000&vnp_Command=pay&vnp_CreateDate=20261211102536&vnp_CurrCode=VND&vnp_ExpireDate=20261211103533&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+23&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=0abe32b3d3e04126b419d008b9abbb04&vnp_Version=2.1.0&vnp_SecureHash=987736d04fa9ff95282bfedddd210e5177d45ee4cee680017b9b7141a0cf2c00f8eb519522b57149e1c150ffd318c7039d216554e351e13f1d387a2da9668092	2026-12-11 10:35:33	2	20261211102536	VNPAY
23	25	20000	7bad27bc2e354aafb7d8cf94630a18f0	15766077	NCB	00	SUCCESS	2026-12-11 10:58:49	2026-12-11 10:58:04.880839	12	09f0c7e6-cbae-4a04-80db-73dc78595302	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=2000000&vnp_Command=pay&vnp_CreateDate=20261211105804&vnp_CurrCode=VND&vnp_ExpireDate=20261211110802&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+25&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=7bad27bc2e354aafb7d8cf94630a18f0&vnp_Version=2.1.0&vnp_SecureHash=fc5845dcb561421e65f744c7bee24c0f66eec5f25fe9b498eb348b386769b075aa79a6a7f0733a951078354ba768c9e2df1f36b4bda7aedce110ee59bd382136	2026-12-11 11:08:02	2	20261211105804	VNPAY
24	26	40000	00a652759205454b89a9663c25df46be	15766247	NCB	00	SUCCESS	2026-12-11 13:25:37	2026-12-11 13:24:17.434706	5	0ce1df72-852a-488c-9b09-43b815e02a5d	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=4000000&vnp_Command=pay&vnp_CreateDate=20261211132417&vnp_CurrCode=VND&vnp_ExpireDate=20261211133413&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+26&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=00a652759205454b89a9663c25df46be&vnp_Version=2.1.0&vnp_SecureHash=03635ad97d7fb5a2e3f0737565e59976436210cbce3afe51457d667fc930cfaafdb46fb18b699e349f691d518bce436fb3f64f0e8ed8ab33365ebfa64d11f041	2026-12-11 13:34:13	2	20261211132417	VNPAY
25	27	20000	1592754b12c943b7b4abcfef7d2ba330	15766427	NCB	00	SUCCESS	2026-12-11 14:39:48	2026-12-11 14:39:30.898729	5	e2860b9e-78ce-443c-9d5a-27238239ec0a	https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html?vnp_Amount=2000000&vnp_Command=pay&vnp_CreateDate=20261211143930&vnp_CurrCode=VND&vnp_ExpireDate=20261211144928&vnp_IpAddr=172.18.0.10&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+27&vnp_OrderType=other&vnp_ReturnUrl=https%3A%2F%2Fsgu-foodrescue.vercel.app%2Fpayment%2Fresult&vnp_TmnCode=QUVZLGJ2&vnp_TxnRef=1592754b12c943b7b4abcfef7d2ba330&vnp_Version=2.1.0&vnp_SecureHash=7244f52e695b697b1b9146b016e8542252e35f56e1fcab043a7db53bf755b05d6ff1a8a693c4b47572b79d144279eb23df3dd04e225a16ab619e500f2efe4c8a	2026-12-11 14:49:28	2	20261211143930	VNPAY
\.


--
-- Data for Name: payout_items; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.payout_items (payout_id, order_id, gross_amount, commission_amount, net_amount, active) FROM stdin;
1	3	20000	3000	17000	t
1	4	20000	3000	17000	t
1	12	20000	3000	17000	t
1	13	20000	3000	17000	t
1	14	40000	6000	34000	t
1	19	20000	3000	17000	t
2	20	10000	1500	8500	t
3	22	50000	7500	42500	t
\.


--
-- Data for Name: payouts; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.payouts (id, payout_code, store_id, period_from, period_to, order_count, gross_amount, commission_amount, net_amount, bank_name, bank_account_no, bank_account_name, status, transfer_ref, note, created_by, created_at, paid_by, paid_at, idempotency_key) FROM stdin;
1	PO-6e638da0dac04df48a0305c4	1	2026-11-12	2026-12-11	6	140000	21000	119000	MB BANK	0961589023	NGUYEN VIET HOANG	PAID	21121	\N	3	2026-12-11 01:25:00.503941	1	2026-12-11 01:27:07.085855	fb283364-b91a-46e4-a61a-27a9599f618e
3	PO-2f92f0e7ddad446db539a7b0	3	2026-11-12	2026-12-11	1	50000	7500	42500	TP Bank	10007031850	Cơm tấm 36	PAID	FT111111111111111	\N	9	2026-12-11 08:59:25.708893	1	2026-12-11 09:00:10.823774	344b37b2-5fd8-4ab7-bdf9-a09b8312b1f2
2	PO-8680d7f0180b40d98c9768c6	3	2026-11-12	2026-12-11	1	10000	1500	8500	TP Bank	10007031850	Cơm tấm 36	PAID	FT111111111111112	\N	9	2026-12-11 08:55:24.557434	1	2026-12-11 09:00:16.482793	ab141410-5c3c-4c5a-8cd1-c99549cc498c
\.


--
-- Data for Name: refunds; Type: TABLE DATA; Schema: public; Owner: finance_app
--

COPY public.refunds (id, refund_code, order_id, payment_id, amount, reason, status, gateway_ref, note, requested_by, requested_at, processed_by, processed_at, aggregate_version) FROM stdin;
1	RF-c2f7a4c765ce4b159fbd6d67	15	14	163000	CUSTOMER_CANCELLED	COMPLETED	de2323232	\N	5	2026-12-11 00:41:26.645109	1	2026-12-11 01:27:23.014505	2
2	RF-296a7f8ae5094330ad1a7419	21	20	12000	CUSTOMER_CANCELLED	COMPLETED	FR-261211-8264	\N	10	2026-12-11 08:50:03.690388	1	2026-12-11 08:52:24.355632	2
3	RF-1f68fd1f692a49f088aa75af	23	22	12000	CUSTOMER_CANCELLED	PENDING	\N	\N	12	2026-12-11 10:28:09.694085	\N	\N	1
4	RF-6dfd899ab5134983b2715248	25	23	20000	CUSTOMER_CANCELLED	PENDING	\N	\N	12	2026-12-11 10:59:12.052406	\N	\N	1
5	RF-9f992fad2e734d2db8a1b068	26	24	40000	CUSTOMER_CANCELLED	PENDING	\N	\N	5	2026-12-11 13:26:38.947431	\N	\N	1
\.


--
-- Name: payments_id_seq; Type: SEQUENCE SET; Schema: public; Owner: finance_app
--

SELECT pg_catalog.setval('public.payments_id_seq', 25, true);


--
-- Name: payouts_id_seq; Type: SEQUENCE SET; Schema: public; Owner: finance_app
--

SELECT pg_catalog.setval('public.payouts_id_seq', 3, true);


--
-- Name: refunds_id_seq; Type: SEQUENCE SET; Schema: public; Owner: finance_app
--

SELECT pg_catalog.setval('public.refunds_id_seq', 5, true);


--
-- Name: finance_refund_requests finance_refund_requests_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.finance_refund_requests
    ADD CONSTRAINT finance_refund_requests_pkey PRIMARY KEY (order_id);


--
-- Name: flyway_schema_history flyway_schema_history_pk; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.flyway_schema_history
    ADD CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank);


--
-- Name: inbox_events inbox_events_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.inbox_events
    ADD CONSTRAINT inbox_events_pkey PRIMARY KEY (consumer_name, event_id);


--
-- Name: order_snapshots order_snapshots_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.order_snapshots
    ADD CONSTRAINT order_snapshots_pkey PRIMARY KEY (order_id);


--
-- Name: outbox_events outbox_events_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.outbox_events
    ADD CONSTRAINT outbox_events_pkey PRIMARY KEY (event_id);


--
-- Name: payment_inquiry_attempts payment_inquiry_attempts_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payment_inquiry_attempts
    ADD CONSTRAINT payment_inquiry_attempts_pkey PRIMARY KEY (request_id);


--
-- Name: payment_reconciliations payment_reconciliations_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payment_reconciliations
    ADD CONSTRAINT payment_reconciliations_pkey PRIMARY KEY (payment_id);


--
-- Name: payments payments_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payments
    ADD CONSTRAINT payments_pkey PRIMARY KEY (id);


--
-- Name: payments payments_txn_ref_key; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payments
    ADD CONSTRAINT payments_txn_ref_key UNIQUE (txn_ref);


--
-- Name: payout_items payout_items_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payout_items
    ADD CONSTRAINT payout_items_pkey PRIMARY KEY (payout_id, order_id);


--
-- Name: payouts payouts_payout_code_key; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payouts
    ADD CONSTRAINT payouts_payout_code_key UNIQUE (payout_code);


--
-- Name: payouts payouts_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payouts
    ADD CONSTRAINT payouts_pkey PRIMARY KEY (id);


--
-- Name: refunds refunds_order_id_key; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.refunds
    ADD CONSTRAINT refunds_order_id_key UNIQUE (order_id);


--
-- Name: refunds refunds_pkey; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.refunds
    ADD CONSTRAINT refunds_pkey PRIMARY KEY (id);


--
-- Name: refunds refunds_refund_code_key; Type: CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.refunds
    ADD CONSTRAINT refunds_refund_code_key UNIQUE (refund_code);


--
-- Name: flyway_schema_history_s_idx; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE INDEX flyway_schema_history_s_idx ON public.flyway_schema_history USING btree (success);


--
-- Name: idx_finance_payment_order; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE INDEX idx_finance_payment_order ON public.payments USING btree (order_id);


--
-- Name: idx_finance_snapshot_store_date; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE INDEX idx_finance_snapshot_store_date ON public.order_snapshots USING btree (store_id, completed_at);


--
-- Name: idx_outbox_pending; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE INDEX idx_outbox_pending ON public.outbox_events USING btree (occurred_at) WHERE (published_at IS NULL);


--
-- Name: idx_payment_inquiry_history; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE INDEX idx_payment_inquiry_history ON public.payment_inquiry_attempts USING btree (payment_id, requested_at DESC);


--
-- Name: idx_pending_payment_expiry; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE INDEX idx_pending_payment_expiry ON public.payments USING btree (expires_at, id) WHERE ((status)::text = 'PENDING'::text);


--
-- Name: uq_payment_live_order; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE UNIQUE INDEX uq_payment_live_order ON public.payments USING btree (order_id) WHERE ((status)::text = ANY ((ARRAY['PENDING'::character varying, 'SUCCESS'::character varying])::text[]));


--
-- Name: uq_payment_request; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE UNIQUE INDEX uq_payment_request ON public.payments USING btree (customer_id, idempotency_key);


--
-- Name: uq_payout_order_active; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE UNIQUE INDEX uq_payout_order_active ON public.payout_items USING btree (order_id) WHERE active;


--
-- Name: uq_payout_request; Type: INDEX; Schema: public; Owner: finance_app
--

CREATE UNIQUE INDEX uq_payout_request ON public.payouts USING btree (created_by, idempotency_key);


--
-- Name: refunds fk_refunds_payment; Type: FK CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.refunds
    ADD CONSTRAINT fk_refunds_payment FOREIGN KEY (payment_id) REFERENCES public.payments(id);


--
-- Name: payment_inquiry_attempts payment_inquiry_attempts_payment_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payment_inquiry_attempts
    ADD CONSTRAINT payment_inquiry_attempts_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES public.payments(id);


--
-- Name: payment_reconciliations payment_reconciliations_payment_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payment_reconciliations
    ADD CONSTRAINT payment_reconciliations_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES public.payments(id);


--
-- Name: payout_items payout_items_order_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payout_items
    ADD CONSTRAINT payout_items_order_id_fkey FOREIGN KEY (order_id) REFERENCES public.order_snapshots(order_id);


--
-- Name: payout_items payout_items_payout_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: finance_app
--

ALTER TABLE ONLY public.payout_items
    ADD CONSTRAINT payout_items_payout_id_fkey FOREIGN KEY (payout_id) REFERENCES public.payouts(id);


--
-- PostgreSQL database dump complete
--

\unrestrict LHIilmZQhxazlvTpx8RtvshaheTrZzM7WH7fHKfzCuQoHT4ZjZuWUC9cQA8Q0s0

